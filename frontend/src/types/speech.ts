export interface SpeechRecognitionAlternative {
    transcript: string
    confidence: number
}

export interface SpeechRecognitionResult {
    readonly isFinal: boolean
    readonly length: number
    readonly [index: number]: SpeechRecognitionAlternative
}

export interface SpeechRecognitionResultEvent extends Event {
    readonly resultIndex: number
    readonly results: {
        readonly length: number
        readonly [index: number]: SpeechRecognitionResult
    }
}

export interface SpeechRecognitionErrorEvent extends Event {
    readonly error: string
    readonly message: string
}

export interface BrowserSpeechRecognition {
    lang: string
    continuous: boolean
    interimResults: boolean
    maxAlternatives: number

    onstart: (() => void) | null
    onend: (() => void) | null
    onresult: ((event: SpeechRecognitionResultEvent) => void) | null
    onerror: ((event: SpeechRecognitionErrorEvent) => void) | null

    start(): void
    stop(): void
    abort(): void
}

export type SpeechRecognitionConstructor =
    new () => BrowserSpeechRecognition

export interface SpeechRecognitionWindow extends Window {
    SpeechRecognition?: SpeechRecognitionConstructor
    webkitSpeechRecognition?: SpeechRecognitionConstructor
}
