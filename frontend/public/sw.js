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
