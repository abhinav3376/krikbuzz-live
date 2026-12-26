import { defineConfig, type Plugin } from 'vite'
import react from '@vitejs/plugin-react'
import { createHash } from 'node:crypto'
import { readFileSync, writeFileSync } from 'node:fs'
import { resolve } from 'node:path'

function krikbuzzServiceWorker(): Plugin {
    return {
        name: 'krikbuzz-service-worker',
        apply: 'build',
        enforce: 'post',

        writeBundle(options, bundle) {
            const outputDirectory = resolve(
                options.dir ?? 'dist'
            )

            const assets = [
                '/index.html',
                '/manifest.webmanifest',
                '/icons/icon-192.png',
                '/icons/icon-512.png',
                '/icons/icon-maskable-512.png',
                ...Object.keys(bundle)
                    .filter(name => name.startsWith('assets/'))
                    .map(name => `/${name}`),
            ]

            const uniqueAssets = [...new Set(assets)].sort()

            const workerPath = resolve(
                outputDirectory,
                'sw.js'
            )

            const template = readFileSync(
                workerPath,
                'utf8'
            )

            const hash = createHash('sha256')

            hash.update(template)

            for (const asset of uniqueAssets) {
                hash.update(asset)

                hash.update(
                    readFileSync(
                        resolve(
                            outputDirectory,
                            asset.slice(1)
                        )
                    )
                )
            }

            const version = hash.digest('hex').slice(0, 16)

            const worker = template
                .replace('__BUILD_VERSION__', version)
                .replace(
                    '__PRECACHE_ASSETS__',
                    JSON.stringify(uniqueAssets)
                )

            writeFileSync(workerPath, worker, 'utf8')

            console.log(
                `[Krikbuzz PWA] Build ${version}: ` +
                `${uniqueAssets.length} precached assets`
            )
        },
    }
}

export default defineConfig({
    plugins: [
        react(),
        krikbuzzServiceWorker(),
    ],

    server: {
        port: 5173,
        strictPort: true,

        proxy: {
            '/api': {
                target: 'http://localhost:8080',
                changeOrigin: true,
            },

            '/ws': {
                target: 'ws://localhost:8080',
                ws: true,
                changeOrigin: true,
            },
        },
    },
})
