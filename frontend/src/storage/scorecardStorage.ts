import type { Ball, Match } from '../types/match'
import type { OfflineScorecard } from '../types/offline'

const DB_NAME = 'krikbuzz-offline'
const DB_VERSION = 1
const STORE_NAME = 'scorecards'
const MAX_BALLS = 50
const MAX_SCORECARDS = 5

let databasePromise: Promise<IDBDatabase> | null = null

function openDatabase(): Promise<IDBDatabase> {
    if (databasePromise) {
        return databasePromise
    }

    databasePromise = new Promise<IDBDatabase>((resolve, reject) => {
        if (!('indexedDB' in window)) {
            reject(new Error('IndexedDB is unavailable'))
            return
        }

        const request = indexedDB.open(DB_NAME, DB_VERSION)

        request.onupgradeneeded = () => {
            const database = request.result

            if (!database.objectStoreNames.contains(STORE_NAME)) {
                database.createObjectStore(STORE_NAME, {
                    keyPath: 'matchId',
                })
            }
        }

        request.onsuccess = () => {
            const database = request.result

            database.onversionchange = () => {
                database.close()
                databasePromise = null
            }

            database.onclose = () => {
                databasePromise = null
            }

            resolve(database)
        }

        request.onerror = () => {
            reject(request.error)
        }

        request.onblocked = () => {
            console.warn('Krikbuzz offline database upgrade blocked')
        }
    }).catch(error => {
        databasePromise = null
        throw error
    })

    return databasePromise
}

export async function saveScorecard(
    match: Match,
    balls: Ball[],
): Promise<void> {
    const database = await openDatabase()

    const snapshot: OfflineScorecard = {
        matchId: match.id,
        match: { ...match },
        balls: balls
            .filter(ball =>
                ball.matchId === match.id &&
                ball.seq <= match.lastSeq &&
                ball.cycleNumber === match.cycleNumber &&
                ball.innings === match.innings
            )
            .slice(-MAX_BALLS),
        savedAt: Date.now(),
        schemaVersion: 1,
    }

    return new Promise<void>((resolve, reject) => {
        const transaction = database.transaction(
            STORE_NAME,
            'readwrite',
        )

        const store = transaction.objectStore(STORE_NAME)

        const existingRequest = store.get(match.id)

        existingRequest.onsuccess = () => {
            const existing = existingRequest.result as
                OfflineScorecard | undefined

            if (
                existing &&
                existing.match.lastSeq > snapshot.match.lastSeq
            ) {
                return
            }

            store.put(snapshot)

            const allRequest = store.getAll()

            allRequest.onsuccess = () => {
                const records =
                    allRequest.result as OfflineScorecard[]

                records
                    .sort((a, b) => b.savedAt - a.savedAt)
                    .slice(MAX_SCORECARDS)
                    .forEach(record => {
                        store.delete(record.matchId)
                    })
            }
        }

        transaction.oncomplete = () => resolve()

        transaction.onerror = () => {
            reject(transaction.error)
        }

        transaction.onabort = () => {
            reject(transaction.error)
        }
    })
}

export async function loadScorecard(
    matchId: string,
): Promise<OfflineScorecard | null> {
    const database = await openDatabase()

    return new Promise((resolve, reject) => {
        const transaction = database.transaction(
            STORE_NAME,
            'readonly',
        )

        const request = transaction
            .objectStore(STORE_NAME)
            .get(matchId)

        request.onsuccess = () => {
            const snapshot = request.result as
                OfflineScorecard | undefined

            if (
                !snapshot ||
                snapshot.schemaVersion !== 1 ||
                snapshot.matchId !== matchId ||
                snapshot.match?.id !== matchId ||
                !Array.isArray(snapshot.balls) ||
                !Number.isFinite(snapshot.savedAt)
            ) {
                resolve(null)
                return
            }

            resolve(snapshot)
        }

        request.onerror = () => reject(request.error)
    })
}

export async function clearScorecard(
    matchId: string,
): Promise<void> {
    const database = await openDatabase()

    return new Promise<void>((resolve, reject) => {
        const transaction = database.transaction(
            STORE_NAME,
            'readwrite',
        )

        transaction
            .objectStore(STORE_NAME)
            .delete(matchId)

        transaction.oncomplete = () => resolve()

        transaction.onerror = () => {
            reject(transaction.error)
        }

        transaction.onabort = () => {
            reject(transaction.error)
        }
    })
}
