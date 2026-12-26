import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'

import {
    Sparkles,
    Send,
    LoaderCircle,
    CircleAlert,
    ShieldCheck,
    MessageCircle,
    Trash2,
    Mic,
    Square,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'
import { useSpeechRecognition } from '../../hooks/useSpeechRecognition'
import { askMatch } from '../../api/askApi'
import { ApiError } from '../../api/client'

import './AskPanel.css'

interface AskPanelProps {
    matchId: string
}

interface QuestionAnswer {
    id: number
    question: string
    answer: string
    createdAt: string
}

const MAX_QUESTION_LENGTH = 300
const HISTORY_LIMIT = 10
const REQUEST_TIMEOUT_MS = 20000

const SUGGESTED_QUESTIONS = [
    'Current score',
    'Run rate',
    'Top scorer',
    'Top bowler',
    'Last ball',
    'Last over',
    'Target',
    'Innings summary',
]

function getErrorMessage(error: unknown): string {
    if (error instanceof ApiError) {
        switch (error.status) {
            case 400:
                return 'Please enter a valid question.'

            case 401:
                return 'Your session has expired. Please sign in again.'

            case 403:
                return 'You are not authorized to ask questions.'

            case 404:
                return 'This match is no longer available.'

            case 429:
                return 'Question limit reached. Please wait up to one minute.'

            case 0:
                return 'Unable to connect. Check your internet connection.'

            case 503:
                return 'The match assistant is temporarily unavailable.'

            default:
                return 'Unable to answer your question. Please try again.'
        }
    }

    return 'Unable to answer your question. Please try again.'
}

export default function AskPanel({
                                     matchId,
                                 }: AskPanelProps) {
    const {
        user,
        token,
        isAuthenticated,
    } = useAuth()

    return (
        <AskPanelContent
            key={`${matchId}:${user?.id ?? 'guest'}:${token ?? ''}`}
            matchId={matchId}
            token={isAuthenticated ? token : null}
        />
    )
}

interface AskPanelContentProps {
    matchId: string
    token: string | null | undefined
}

function AskPanelContent({
                             matchId,
                             token,
                         }: AskPanelContentProps) {
    const [question, setQuestion] = useState('')
    const [history, setHistory] = useState<QuestionAnswer[]>([])
    const [pendingQuestion, setPendingQuestion] =
        useState<string | null>(null)

    const [loading, setLoading] = useState(false)
    const [error, setError] = useState<string | null>(null)

    const requestRef = useRef<AbortController | null>(null)
    const historyRef = useRef<HTMLDivElement>(null)
    const nextIdRef = useRef(1)

    const speech = useSpeechRecognition(text => {
        setQuestion(text.slice(0, MAX_QUESTION_LENGTH))
        setError(null)
    })

    const canSubmit =
        Boolean(token) &&
        !speech.listening &&
        !loading &&
        question.trim().length > 0 &&
        question.length <= MAX_QUESTION_LENGTH

    useEffect(() => {
        return () => {
            requestRef.current?.abort()
            requestRef.current = null
        }
    }, [])

    useEffect(() => {
        const container = historyRef.current

        if (container) {
            container.scrollTop = container.scrollHeight
        }
    }, [history, pendingQuestion, error])

    async function submitQuestion(value: string) {
        const text = value.trim()

        if (
            !token ||
            requestRef.current ||
            !text ||
            text.length > MAX_QUESTION_LENGTH
        ) {
            return
        }

        const controller = new AbortController()

        requestRef.current = controller

        let timedOut = false

        const timeout = window.setTimeout(() => {
            timedOut = true
            controller.abort()
        }, REQUEST_TIMEOUT_MS)

        setLoading(true)
        setError(null)
        setPendingQuestion(text)

        try {
            const response = await askMatch(
                matchId,
                { question: text },
                token,
                controller.signal,
            )

            if (
                !response ||
                typeof response.answer !== 'string' ||
                !response.answer.trim()
            ) {
                throw new Error('Invalid answer response.')
            }

            if (
                controller.signal.aborted ||
                requestRef.current !== controller
            ) {
                return
            }

            const entry: QuestionAnswer = {
                id: nextIdRef.current++,
                question: text,
                answer: response.answer.trim(),
                createdAt: new Date().toISOString(),
            }

            setHistory(previous =>
                [...previous, entry].slice(-HISTORY_LIMIT),
            )

            setQuestion('')
        } catch (requestError) {
            if (requestRef.current !== controller) {
                return
            }

            if (timedOut) {
                setError(
                    'The request took too long. Please try again.',
                )
            } else if (!controller.signal.aborted) {
                setError(getErrorMessage(requestError))
            }
        } finally {
            window.clearTimeout(timeout)

            if (requestRef.current === controller) {
                requestRef.current = null
                setLoading(false)
                setPendingQuestion(null)
            }
        }
    }

    function handleSubmit(
        event: FormEvent<HTMLFormElement>,
    ) {
        event.preventDefault()

        if (canSubmit) {
            void submitQuestion(question)
        }
    }

    function handleSuggestion(value: string) {
        if (!token || loading || speech.listening || requestRef.current) {
            return
        }

        setQuestion(value)
        void submitQuestion(value)
    }

    return (
        <section
            className="content-card ask-panel"
            aria-label="Ask Match assistant"
        >
            <div className="card-header">
                <div>
                    <span className="section-eyebrow">
                        MATCH INTELLIGENCE
                    </span>

                    <h2 className="ask-panel-title">
                        <Sparkles size={21} />
                        Ask Match
                    </h2>
                </div>

                {history.length > 0 && (
                    <button
                        type="button"
                        className="ask-clear-button"
                        disabled={loading || speech.listening}
                        aria-label="Clear question history"
                        title="Clear question history"
                        onClick={() => {
                            setHistory([])
                            setError(null)
                        }}
                    >
                        <Trash2 size={17} />
                    </button>
                )}
            </div>

            <div className="ask-grounding-notice">
                <ShieldCheck size={17} />

                <span>
                    Answers grounded in recorded match data.
                </span>
            </div>

            <p className="ask-suggestions-label">
                Try asking
            </p>

            <div className="ask-suggestions">
                {SUGGESTED_QUESTIONS.map(suggestion => (
                    <button
                        key={suggestion}
                        type="button"
                        disabled={!token || loading || speech.listening}
                        onClick={() =>
                            handleSuggestion(suggestion)
                        }
                    >
                        {suggestion}
                    </button>
                ))}
            </div>

            <div
                className="ask-history"
                ref={historyRef}
                role="log"
                aria-label="Match questions and answers"
                aria-live="polite"
                tabIndex={0}
            >
                {history.length === 0 &&
                    !pendingQuestion && (
                        <div className="ask-empty">
                            <MessageCircle size={30} />

                            <strong>
                                Your match, explained
                            </strong>

                            <p>
                                Ask about scores, players,
                                wickets, run rates or recent
                                deliveries.
                            </p>
                        </div>
                    )}

                {history.map(entry => (
                    <article
                        key={entry.id}
                        className="ask-exchange"
                    >
                        <div className="ask-question">
                            <span>You</span>
                            <p>{entry.question}</p>
                        </div>

                        <div className="ask-answer">
                            <div className="ask-answer-heading">
                                <Sparkles size={15} />
                                <strong>Match assistant</strong>
                            </div>

                            <p>{entry.answer}</p>

                            <time dateTime={entry.createdAt}>
                                {new Date(
                                    entry.createdAt,
                                ).toLocaleTimeString([], {
                                    hour: '2-digit',
                                    minute: '2-digit',
                                })}
                            </time>
                        </div>
                    </article>
                ))}

                {pendingQuestion && (
                    <article className="ask-exchange">
                        <div className="ask-question">
                            <span>You</span>
                            <p>{pendingQuestion}</p>
                        </div>

                        <div
                            className="ask-loading"
                            role="status"
                        >
                            <LoaderCircle
                                size={19}
                                className="spin"
                            />

                            Checking match data...
                        </div>
                    </article>
                )}
            </div>

            {token ? (
                <form
                    className="ask-form"
                    onSubmit={handleSubmit}
                >
                    {error && (
                        <div
                            className="ask-error"
                            role="alert"
                        >
                            <CircleAlert size={17} />
                            <span>{error}</span>
                        </div>
                    )}



                    {speech.listening && (
                        <div
                            className="ask-voice-preview"
                            role="status"
                        >
                            {speech.interimTranscript ||
                                (speech.status === 'starting'
                                    ? 'Starting microphone...'
                                    : speech.status === 'stopping'
                                        ? 'Finishing transcription...'
                                        : 'Listening... Speak your question.')}
                        </div>
                    )}

                    {speech.error && (
                        <div className="ask-error" role="alert">
                            <CircleAlert size={17} />
                            <span>{speech.error}</span>
                        </div>
                    )}

                    <div className="ask-input-row">
                        <textarea
                            aria-label="Ask a match question"
                            placeholder="Ask about the live match..."
                            value={question}
                            maxLength={MAX_QUESTION_LENGTH}
                            rows={2}
                            disabled={loading || speech.listening}
                            onChange={event => {
                                setQuestion(event.target.value)
                                setError(null)
                            }}
                            onKeyDown={event => {
                                if (
                                    event.key === 'Enter' &&
                                    !event.shiftKey &&
                                    !event.nativeEvent.isComposing
                                ) {
                                    event.preventDefault()
                                    event.currentTarget.form
                                        ?.requestSubmit()
                                }
                            }}
                        />

                        {speech.supported && (
                            <button
                                type="button"
                                className={`ask-mic-button ${speech.listening ? 'is-listening' : ''}`}
                                disabled={loading || speech.status === 'stopping'}
                                aria-label={speech.listening
                                    ? 'Stop voice recognition'
                                    : 'Ask using microphone'}
                                title={speech.listening
                                    ? 'Stop listening'
                                    : 'Ask with voice'}
                                aria-pressed={speech.listening}
                                onClick={() => {
                                    if (speech.listening) {
                                        speech.stopListening()
                                    } else {
                                        speech.startListening()
                                    }
                                }}
                            >
                                {speech.listening
                                    ? <Square size={19} />
                                    : <Mic size={19} />}
                            </button>
                        )}

                        <button
                            type="submit"
                            className="ask-send-button"
                            disabled={!canSubmit}
                            aria-label={
                                loading
                                    ? 'Processing question'
                                    : 'Ask question'
                            }
                        >
                            {loading ? (
                                <LoaderCircle
                                    size={20}
                                    className="spin"
                                />
                            ) : (
                                <Send size={19} />
                            )}
                        </button>
                    </div>

                    <div className="ask-form-footer">
                        <span>5 questions per minute</span>

                        <span>
                            {question.length}/{MAX_QUESTION_LENGTH}
                        </span>
                    </div>
                </form>
            ) : (
                <div className="ask-guest">
                    <ShieldCheck size={22} />

                    <div>
                        <strong>Unlock Ask Match</strong>

                        <p>
                            Sign in using the header to ask
                            questions about the live match.
                        </p>
                    </div>
                </div>
            )}
        </section>
    )
}