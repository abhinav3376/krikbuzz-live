import { useEffect, useRef, useState } from 'react'

import type {
    BrowserSpeechRecognition,
    SpeechRecognitionWindow,
} from '../types/speech'

type SpeechStatus = 'idle' | 'starting' | 'listening' | 'stopping'

function getRecognitionConstructor() {
    const browser = window as SpeechRecognitionWindow

    return browser.SpeechRecognition ??
        browser.webkitSpeechRecognition
}

function getSpeechError(code: string): string {
    switch (code) {
        case 'not-allowed':
        case 'service-not-allowed':
            return 'Microphone access was denied or is unavailable.'

        case 'no-speech':
            return 'No speech detected. Please try again.'

        case 'audio-capture':
            return 'No accessible microphone was found.'

        case 'network':
            return 'Speech recognition requires a working connection.'

        case 'language-not-supported':
            return 'The selected speech language is not supported.'

        default:
            return 'Voice recognition failed. You can type your question.'
    }
}

export function useSpeechRecognition(
    onTranscript: (text: string) => void,
    language = 'en-IN',
) {
    const recognitionRef =
        useRef<BrowserSpeechRecognition | null>(null)

    const callbackRef = useRef(onTranscript)

    const [status, setStatus] =
        useState<SpeechStatus>('idle')

    const [interimTranscript, setInterimTranscript] =
        useState('')

    const [error, setError] =
        useState<string | null>(null)

    const supported =
        typeof window !== 'undefined' &&
        Boolean(getRecognitionConstructor())

    useEffect(() => {
        callbackRef.current = onTranscript
    }, [onTranscript])

    useEffect(() => {
        return () => {
            const recognition = recognitionRef.current

            recognitionRef.current = null

            if (recognition) {
                recognition.onstart = null
                recognition.onend = null
                recognition.onresult = null
                recognition.onerror = null

                recognition.abort()
            }
        }
    }, [])

    function startListening() {
        if (recognitionRef.current) {
            return
        }

        setError(null)
        setInterimTranscript('')

        if (!navigator.onLine) {
            setError('Voice recognition is unavailable offline.')
            return
        }

        const Recognition = getRecognitionConstructor()

        if (!Recognition) {
            setError('Voice recognition is not supported by this browser.')
            return
        }

        const recognition = new Recognition()

        recognition.lang = language
        recognition.continuous = false
        recognition.interimResults = true
        recognition.maxAlternatives = 1

        recognitionRef.current = recognition

        let finalTranscript = ''

        recognition.onstart = () => {
            if (recognitionRef.current === recognition) {
                setStatus('listening')
            }
        }

        recognition.onresult = event => {
            if (recognitionRef.current !== recognition) {
                return
            }

            let interim = ''

            for (
                let i = event.resultIndex;
                i < event.results.length;
                i++
            ) {
                const result = event.results[i]
                const text = result[0].transcript

                if (result.isFinal) {
                    finalTranscript += ` ${text}`
                } else {
                    interim += ` ${text}`
                }
            }

            setInterimTranscript(interim.trim())
        }

        recognition.onerror = event => {
            if (recognitionRef.current !== recognition) {
                return
            }

            if (event.error !== 'aborted') {
                setError(getSpeechError(event.error))
            }
        }

        recognition.onend = () => {
            if (recognitionRef.current !== recognition) {
                return
            }

            recognitionRef.current = null

            setStatus('idle')
            setInterimTranscript('')

            const transcript = finalTranscript.trim()

            if (transcript) {
                callbackRef.current(transcript)
            }
        }

        try {
            setStatus('starting')
            recognition.start()
        } catch {
            recognitionRef.current = null

            setStatus('idle')
            setError('Unable to start microphone recognition.')
        }
    }

    function stopListening() {
        const recognition = recognitionRef.current

        if (!recognition) {
            return
        }

        setStatus('stopping')

        try {
            recognition.stop()
        } catch {
            cancelListening()
        }
    }

    function cancelListening() {
        const recognition = recognitionRef.current

        recognitionRef.current = null

        if (recognition) {
            recognition.onstart = null
            recognition.onend = null
            recognition.onresult = null
            recognition.onerror = null

            recognition.abort()
        }

        setStatus('idle')
        setInterimTranscript('')
    }

    return {
        supported,
        status,
        listening: status !== 'idle',
        interimTranscript,
        error,
        startListening,
        stopListening,
        cancelListening,
    }
}
