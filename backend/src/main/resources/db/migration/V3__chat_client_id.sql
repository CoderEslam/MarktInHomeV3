-- Stage 2 chat: client-generated ids make a retried send idempotent per sender.
ALTER TABLE messages ADD COLUMN client_id VARCHAR(64);
CREATE UNIQUE INDEX uq_messages_sender_client_id ON messages (sender_id, client_id) WHERE client_id IS NOT NULL;

-- Conversation list: a user's conversations, newest activity first.
CREATE INDEX idx_conversations_user_a_last ON conversations (user_a_id, last_message_at DESC);
CREATE INDEX idx_conversations_user_b_last ON conversations (user_b_id, last_message_at DESC);
