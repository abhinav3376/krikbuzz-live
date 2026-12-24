
import { useEffect, useRef, useState } from 'react'

import type { FormEvent } from 'react'

import {
    CircleAlert,
    LoaderCircle,
    MessagesSquare,
    Send,
    ShieldCheck,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'
import { chatApi } from '../../api/chatApi'
import { ApiError } from '../../api/client'

import {
    isChatMessage,
    mergeChatMessages,
} from '../../utils/chat'

import type { ChatMessage } from '../../types/chat'
import type { ConnectionStatus } from '../../types/match'

import './ChatPanel.css'

interface ChatPanelProps {
    matchId: string
    messages: ChatMessage[]
    loading: boolean
    error: string | null
    connectionStatus: ConnectionStatus
}

const MAX_MESSAGE_LENGTH = 500
const HISTORY_LIMIT = 50

function getInitials(name: string): string {
    return name
        .trim()
        .split(/\s+/)
        .slice(0, 2)
        .map(part => part.charAt(0).toUpperCase())
        .join('') || '?'
}

function formatTime(value: string): string {
    return new Date(value).toLocaleTimeString([], {
        hour: '2-digit',
        minute: '2-digit',
    })
}

function getErrorMessage(error: unknown): string {
    if (error instanceof ApiError) {
        switch (error.status) {
            case 400:
                return 'Please enter a valid message.'

            case 401:
                return 'Your session has expired. Please sign in again.'

            case 403:
                return 'You are not authorized to send messages.'

            case 422:
                return 'Message blocked by our community guidelines.'

            case 429:
                return 'Too many messages. Please wait a few seconds.'

            case 503:
                return 'AI moderation is temporarily unavailable. Please try again.'

            case 0:
                return 'Unable to connect. Please check your connection.'

            default:
                return 'Unable to send your message. Please try again.'
        }
    }

    return 'Unable to send your message. Please try again.'
}

export default function ChatPanel({
                                      matchId,
                                      messages,
                                      loading,
                                      error,
                                      connectionStatus,
                                  }: ChatPanelProps) {
    const {
        user,
        token,
        isAuthenticated,
    } = useAuth()

    const [draft, setDraft] = useState('')
    const [sending, setSending] = useState(false)
    const [sendError, setSendError] =
        useState<string | null>(null)

    const [submittedMessages, setSubmittedMessages] =
        useState<ChatMessage[]>([])

    const messageListRef =
        useRef<HTMLDivElement>(null)

    const sendingRef = useRef(false)
    const shouldScrollRef = useRef(true)

    const connected =
        connectionStatus === 'connected'

    const canSend =
        isAuthenticated &&
        Boolean(token) &&
        !sending &&
        draft.trim().length > 0 &&
        draft.length <= MAX_MESSAGE_LENGTH

    const visibleMessages = mergeChatMessages(
        messages,
        submittedMessages,
        HISTORY_LIMIT,
    )

    const latestMessageId =
        visibleMessages.at(-1)?.id

    useEffect(() => {
        const list = messageListRef.current

        if (list && shouldScrollRef.current) {
            list.scrollTop = list.scrollHeight
        }
    }, [latestMessageId, loading])

    function handleScroll() {
        const list = messageListRef.current

        if (!list) {
            return
        }

        shouldScrollRef.current =
            list.scrollHeight -
            list.scrollTop -
            list.clientHeight < 60
    }

    async function handleSubmit(
        event: FormEvent<HTMLFormElement>,
    ) {
        event.preventDefault()

        if (!canSend || !token || sendingRef.current) {
            return
        }

        const text = draft.trim()

        sendingRef.current = true
        setSending(true)
        setSendError(null)

        try {
            const response = await chatApi.sendMessage(
                matchId,
                { text },
                token,
            )

            if (
                !isChatMessage(response) ||
                response.matchId !== matchId
            ) {
                throw new Error('Invalid chat response.')
            }

            shouldScrollRef.current = true

            setSubmittedMessages(previous =>
                mergeChatMessages(
                    previous,
                    [response],
                    HISTORY_LIMIT,
                ),
            )

            setDraft('')
        } catch (error) {
            setSendError(getErrorMessage(error))
        } finally {
            sendingRef.current = false
            setSending(false)
        }
    }

    return (
        <section
            className="content-card fan-chat"
            aria-label="Fan chat"
        >
            <div className="card-header">
                <div>
                    <span className="section-eyebrow">
                        FAN COMMUNITY
                    </span>

                    <h2 className="fan-chat-title">
                        <MessagesSquare size={21} />
                        Fan Chat
                    </h2>
                </div>

                <span className="feed-status">
                    <span
                        className={
                            connected
                                ? 'feed-dot'
                                : 'feed-dot feed-dot-offline'
                        }
                    />

                    {connected ? 'Live' : 'Recovering'}
                </span>
            </div>

            <div className="fan-chat-notice">
                <ShieldCheck size={15} />

                <span>
                    AI-moderated community
                </span>
            </div>

            {error && (
                <div
                    className="fan-chat-history-error"
                    role="status"
                >
                    <CircleAlert size={15} />

                    <span>
                        {error} Retrying automatically.
                    </span>
                </div>
            )}

            <div
                ref={messageListRef}
                className="fan-chat-messages"
                onScroll={handleScroll}
                role="log"
                aria-label="Recent fan messages"
                aria-live="polite"
                aria-relevant="additions"
                tabIndex={0}
            >
                {loading &&
                    visibleMessages.length === 0 && (
                        <div className="fan-chat-empty">
                            <LoaderCircle
                                size={24}
                                className="spin"
                            />

                            <p>Loading fan chat...</p>
                        </div>
                    )}

                {!loading &&
                    visibleMessages.length === 0 && (
                        <div className="fan-chat-empty">
                            <MessagesSquare size={30} />

                            <strong>
                                {error
                                    ? 'Chat temporarily unavailable'
                                    : 'Start the conversation'}
                            </strong>

                            <p>
                                {error
                                    ? 'Waiting for chat history.'
                                    : 'Share your thoughts about the match.'}
                            </p>
                        </div>
                    )}

                {visibleMessages.map(message => {
                    const ownMessage =
                        user?.id === message.userId

                    return (
                        <article
                            key={message.id}
                            className={`fan-chat-message ${
                                ownMessage
                                    ? 'fan-chat-message-own'
                                    : ''
                            }`}
                        >
                            <div
                                className="fan-chat-avatar"
                                aria-hidden="true"
                            >
                                {getInitials(message.name)}
                            </div>

                            <div className="fan-chat-message-body">
                                <div className="fan-chat-message-header">
                                    <strong>
                                        {message.name}

                                        {ownMessage && (
                                            <span className="fan-chat-you">
                                                {' '}You
                                            </span>
                                        )}
                                    </strong>

                                    <time
                                        dateTime={message.createdAt}
                                    >
                                        {formatTime(message.createdAt)}
                                    </time>
                                </div>

                                <p>{message.text}</p>
                            </div>
                        </article>
                    )
                })}
            </div>

            {isAuthenticated && token ? (
                <form
                    className="fan-chat-form"
                    onSubmit={handleSubmit}
                >
                    {sendError && (
                        <div
                            className="fan-chat-send-error"
                            role="alert"
                        >
                            <CircleAlert size={16} />

                            <span>{sendError}</span>
                        </div>
                    )}

                    <div className="fan-chat-input-row">
                        <textarea
                            aria-label="Your chat message"
                            placeholder="Share your thoughts..."
                            value={draft}
                            maxLength={MAX_MESSAGE_LENGTH}
                            disabled={sending}
                            rows={2}
                            onChange={event => {
                                setDraft(event.target.value)
                                setSendError(null)
                            }}
                            onKeyDown={event => {
                                if (
                                    event.key === 'Enter' &&
                                    !event.shiftKey &&
                                    !event.nativeEvent.isComposing
                                ) {
                                    event.preventDefault()
                                    event.currentTarget.form?.requestSubmit()
                                }
                            }}
                        />

                        <button
                            type="submit"
                            className="fan-chat-send-button"
                            disabled={!canSend}
                            aria-label={
                                sending
                                    ? 'Moderating message'
                                    : 'Send message'
                            }
                        >
                            {sending ? (
                                <LoaderCircle
                                    size={20}
                                    className="spin"
                                />
                            ) : (
                                <Send size={19} />
                            )}
                        </button>
                    </div>

                    <div className="fan-chat-form-footer">
                        <span role="status">
                            {sending
                                ? 'Checking message safety...'
                                : 'Keep the conversation respectful.'}
                        </span>

                        <span>
                            {draft.length}/{MAX_MESSAGE_LENGTH}
                        </span>
                    </div>
                </form>
            ) : (
                <div className="fan-chat-guest">
                    <ShieldCheck size={21} />

                    <div>
                        <strong>Join the conversation</strong>

                        <p>
                            Sign in using the header to send
                            messages and interact with fans.
                        </p>
                    </div>
                </div>
            )}
        </section>
    )
}
