const CACHE_NAME = 'krikbuzz-shell-__BUILD_VERSION__'
const CACHE_PREFIX = 'krikbuzz-shell-'
const ASSETS = __PRECACHE_ASSETS__

const assetUrls = new Set(
    ASSETS.map(path => new URL(path, self.location.origin).href)
)

self.addEventListener('install', event => {
    event.waitUntil(
        caches.open(CACHE_NAME)
            .then(cache => cache.addAll(ASSETS))
    )
})

self.addEventListener('activate', event => {
    event.waitUntil(
        caches.keys()
            .then(keys => Promise.all(
                keys
                    .filter(key =>
                        key.startsWith(CACHE_PREFIX) &&
                        key !== CACHE_NAME
                    )
                    .map(key => caches.delete(key))
            ))
            .then(() => self.clients.claim())
    )
})

async function serveCachedAsset(cacheKey, request) {
    const cache = await caches.open(CACHE_NAME)

    const cached = await cache.match(cacheKey, {
        ignoreVary: true
    })

    if (cached) {
        return cached
    }

    return fetch(request)
}

self.addEventListener('fetch', event => {
    const request = event.request
    const url = new URL(request.url)

    if (
        request.method !== 'GET' ||
        url.origin !== self.location.origin ||
        url.pathname === '/api' ||
        url.pathname.startsWith('/api/') ||
        url.pathname === '/actuator' ||
        url.pathname.startsWith('/actuator/') ||
        url.pathname === '/ws' ||
        request.headers.has('Authorization')
    ) {
        return
    }

    if (
        request.mode === 'navigate' &&
        url.pathname === '/'
    ) {
        event.respondWith(
            serveCachedAsset('/index.html', request)
        )
        return
    }

    if (assetUrls.has(url.href)) {
        event.respondWith(
            serveCachedAsset(url.href, request)
        )
    }
})


self.addEventListener('push', (event) => {
    if (!event.data) {
        return;
    }

    let payload;

    try {
        payload = event.data.json();
    } catch {
        return;
    }

    if (
        !payload ||
        payload.type !== 'wicket' ||
        typeof payload.body !== 'string' ||
        typeof payload.matchId !== 'string' ||
        !Number.isSafeInteger(payload.seq) ||
        payload.seq <= 0
    ) {
        return;
    }

    event.waitUntil(
        self.registration.showNotification(
            'WICKET! - Krikbuzz Live',
            {
                body: payload.body.slice(0, 240),
                icon: '/icons/icon-192.png',
                tag: `wicket-${payload.matchId}-${payload.seq}`,
                renotify: false,
                data: {
                    matchId: payload.matchId,
                    seq: payload.seq
                }
            }
        )
    );
});

self.addEventListener('notificationclick', (event) => {
    event.notification.close();

    event.waitUntil(
        (async () => {
            const windows = await self.clients.matchAll({
                type: 'window',
                includeUncontrolled: true
            });

            for (const client of windows) {
                const url = new URL(client.url);

                if (url.origin === self.location.origin) {
                    await client.focus();
                    return;
                }
            }

            await self.clients.openWindow(
                new URL('/', self.location.origin).href
            );
        })()
    );
});
