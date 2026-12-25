-- MarktInHome relational schema (spec section 6). Later changes go in V2+, never edit this file.

-- 6.1 Users and devices
CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id     VARCHAR(128) UNIQUE,
    name          VARCHAR(255) NOT NULL,
    email         VARCHAR(320) NOT NULL,
    password_hash VARCHAR(100),
    phone         VARCHAR(64),
    address       VARCHAR(512),
    image_url     VARCHAR(1024),
    role          VARCHAR(16) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    status        VARCHAR(16) NOT NULL DEFAULT 'OFFLINE' CHECK (status IN ('ONLINE', 'OFFLINE')),
    last_seen_at  TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));

CREATE TABLE device_tokens (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token      VARCHAR(512) NOT NULL UNIQUE,
    platform   VARCHAR(32),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_device_tokens_user ON device_tokens (user_id);

CREATE TABLE access_tokens (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash   VARCHAR(100) NOT NULL UNIQUE,
    device_name  VARCHAR(255),
    last_used_at TIMESTAMPTZ,
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ
);
CREATE INDEX idx_access_tokens_user ON access_tokens (user_id);

CREATE TABLE password_reset_codes (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    code_hash  VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_password_reset_codes_user ON password_reset_codes (user_id);

-- 6.2 Catalog
CREATE TABLE parent_categories (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id  VARCHAR(128) UNIQUE,
    name       VARCHAR(255) NOT NULL,
    image_url  VARCHAR(1024),
    sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE child_categories (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id VARCHAR(128) UNIQUE,
    parent_id BIGINT NOT NULL REFERENCES parent_categories (id) ON DELETE CASCADE,
    name      VARCHAR(255) NOT NULL,
    image_url VARCHAR(1024)
);
CREATE INDEX idx_child_categories_parent ON child_categories (parent_id);

CREATE TABLE trademarks (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id VARCHAR(128) UNIQUE,
    name      VARCHAR(255) NOT NULL UNIQUE,
    image_url VARCHAR(1024)
);

CREATE TABLE products (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id         VARCHAR(128) UNIQUE,
    seller_id         BIGINT NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    child_category_id BIGINT NOT NULL REFERENCES child_categories (id) ON DELETE RESTRICT,
    trademark_id      BIGINT REFERENCES trademarks (id) ON DELETE SET NULL,
    name              VARCHAR(255) NOT NULL,
    description_html  TEXT,
    price             NUMERIC(12,2) NOT NULL CHECK (price >= 0),
    last_price        NUMERIC(12,2) NOT NULL CHECK (last_price >= 0),
    discount          NUMERIC(5,2) NOT NULL DEFAULT 0,
    condition         VARCHAR(16) NOT NULL CHECK (condition IN ('NEW', 'USED')),
    keywords          TEXT,
    avg_rating        NUMERIC(3,2) NOT NULL DEFAULT 0,
    rating_count      INT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_products_child_category ON products (child_category_id);
CREATE INDEX idx_products_seller ON products (seller_id);
CREATE INDEX idx_products_trademark ON products (trademark_id);
CREATE INDEX idx_products_discount ON products (discount DESC);
CREATE INDEX idx_products_fts ON products
    USING GIN (to_tsvector('simple', name || ' ' || coalesce(keywords, '')));

CREATE TABLE product_images (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    url        VARCHAR(1024) NOT NULL,
    position   INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_images_product ON product_images (product_id);

CREATE TABLE product_colors (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    name       VARCHAR(64) NOT NULL,
    hex        VARCHAR(16),
    position   INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_colors_product ON product_colors (product_id);

CREATE TABLE product_sizes (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    label      VARCHAR(64) NOT NULL,
    position   INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_product_sizes_product ON product_sizes (product_id);

CREATE TABLE product_ratings (
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    stars      SMALLINT NOT NULL CHECK (stars BETWEEN 1 AND 5),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (product_id, user_id)
);
CREATE INDEX idx_product_ratings_user ON product_ratings (user_id);

CREATE TABLE product_comments (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body       TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_product_comments_product ON product_comments (product_id, created_at DESC);
CREATE INDEX idx_product_comments_user ON product_comments (user_id);

CREATE TABLE favorites (
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, product_id)
);
CREATE INDEX idx_favorites_product ON favorites (product_id);

CREATE TABLE recent_searches (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    query       VARCHAR(255) NOT NULL,
    searched_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_recent_searches_user ON recent_searches (user_id, searched_at DESC);

CREATE TABLE advertisements (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id  VARCHAR(128) UNIQUE,
    text       TEXT,
    image_url  VARCHAR(1024),
    created_by BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_advertisements_created_by ON advertisements (created_by);

-- 6.3 Cart and orders
CREATE TABLE cart_items (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    quantity   INT NOT NULL CHECK (quantity >= 1),
    color      VARCHAR(64) NOT NULL DEFAULT '',
    size       VARCHAR(64) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, product_id, color, size)
);
CREATE INDEX idx_cart_items_product ON cart_items (product_id);

CREATE TABLE orders (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id      VARCHAR(128) UNIQUE,
    buyer_id       BIGINT NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    seller_id      BIGINT NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    status         VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'CANCELLED')),
    recipient_name VARCHAR(255) NOT NULL,
    phone          VARCHAR(64) NOT NULL,
    alt_phone      VARCHAR(64),
    address        VARCHAR(512) NOT NULL,
    latitude       DOUBLE PRECISION,
    longitude      DOUBLE PRECISION,
    total          NUMERIC(12,2) NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    decided_at     TIMESTAMPTZ
);
CREATE INDEX idx_orders_seller_status_created ON orders (seller_id, status, created_at);
CREATE INDEX idx_orders_buyer_created ON orders (buyer_id, created_at);

CREATE TABLE order_items (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id   BIGINT NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    quantity   INT NOT NULL CHECK (quantity >= 1),
    unit_price NUMERIC(12,2) NOT NULL CHECK (unit_price >= 0),
    color      VARCHAR(64) NOT NULL DEFAULT '',
    size       VARCHAR(64) NOT NULL DEFAULT ''
);
CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_product ON order_items (product_id);

-- 6.4 Chat and stories
CREATE TABLE conversations (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_a_id       BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    user_b_id       BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    last_message_at TIMESTAMPTZ,
    CHECK (user_a_id < user_b_id),
    UNIQUE (user_a_id, user_b_id)
);
CREATE INDEX idx_conversations_user_b ON conversations (user_b_id);

CREATE TABLE messages (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id       VARCHAR(128) UNIQUE,
    conversation_id BIGINT NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    sender_id       BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type            VARCHAR(16) NOT NULL
        CHECK (type IN ('TEXT', 'IMAGE', 'VIDEO', 'VOICE', 'FILE', 'CONTACT', 'LOCATION')),
    body            TEXT,
    media_url       VARCHAR(1024),
    reply_to_id     BIGINT REFERENCES messages (id) ON DELETE SET NULL,
    deleted_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_messages_conversation_id ON messages (conversation_id, id DESC);
CREATE INDEX idx_messages_sender ON messages (sender_id);
CREATE INDEX idx_messages_reply_to ON messages (reply_to_id);

CREATE TABLE conversation_reads (
    conversation_id      BIGINT NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    user_id              BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    last_read_message_id BIGINT REFERENCES messages (id) ON DELETE SET NULL,
    PRIMARY KEY (conversation_id, user_id)
);
CREATE INDEX idx_conversation_reads_user ON conversation_reads (user_id);
CREATE INDEX idx_conversation_reads_message ON conversation_reads (last_read_message_id);

CREATE TABLE stories (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    image_url  VARCHAR(1024) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_stories_user ON stories (user_id);
CREATE INDEX idx_stories_expires ON stories (expires_at);

-- 6.5 Groups (social)
CREATE TABLE groups (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id  VARCHAR(128) UNIQUE,
    owner_id   BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(255) NOT NULL,
    details    TEXT,
    image_url  VARCHAR(1024),
    cover_url  VARCHAR(1024),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_groups_owner ON groups (owner_id);

CREATE TABLE posts (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    legacy_id  VARCHAR(128) UNIQUE,
    group_id   BIGINT NOT NULL REFERENCES groups (id) ON DELETE CASCADE,
    author_id  BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body       TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_posts_group_created ON posts (group_id, created_at DESC);
CREATE INDEX idx_posts_author ON posts (author_id);

CREATE TABLE post_media (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    post_id  BIGINT NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    url      VARCHAR(1024) NOT NULL,
    type     VARCHAR(16) NOT NULL CHECK (type IN ('IMAGE', 'VIDEO')),
    position INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_post_media_post ON post_media (post_id);

CREATE TABLE post_reactions (
    post_id  BIGINT NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    user_id  BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    reaction VARCHAR(16) NOT NULL CHECK (reaction IN ('LIKE', 'LOVE', 'HAHA', 'WOW', 'SAD', 'ANGRY')),
    PRIMARY KEY (post_id, user_id)
);
CREATE INDEX idx_post_reactions_user ON post_reactions (user_id);

CREATE TABLE post_comments (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    post_id           BIGINT NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    user_id           BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    parent_comment_id BIGINT REFERENCES post_comments (id) ON DELETE CASCADE,
    body              TEXT NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_post_comments_post ON post_comments (post_id, created_at);
CREATE INDEX idx_post_comments_user ON post_comments (user_id);
CREATE INDEX idx_post_comments_parent ON post_comments (parent_comment_id);

CREATE TABLE comment_likes (
    comment_id BIGINT NOT NULL REFERENCES post_comments (id) ON DELETE CASCADE,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (comment_id, user_id)
);
CREATE INDEX idx_comment_likes_user ON comment_likes (user_id);

-- 6.6 Files
CREATE TABLE uploads (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id     BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    url          VARCHAR(1024) NOT NULL,
    content_type VARCHAR(128),
    size_bytes   BIGINT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_uploads_owner ON uploads (owner_id);
