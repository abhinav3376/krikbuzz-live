export function registerServiceWorker(): void {
    if (
        !import.meta.env.PROD ||
        !window.isSecureContext ||
        !('serviceWorker' in navigator)
    ) {
        return
    }

    const register = () => {
        navigator.serviceWorker
            .register('/sw.js', {
                scope: '/',
                updateViaCache: 'none',
            })
            .catch(error => {
                console.warn(
                    'Krikbuzz service worker registration failed:',
                    error,
                )
            })
    }

    if (document.readyState === 'complete') {
        register()
    } else {
        window.addEventListener('load', register, {
            once: true,
        })
    }
}
