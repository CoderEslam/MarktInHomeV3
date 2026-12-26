-- MarktInHome relational schema (spec section 6), MariaDB 10.11 / MySQL 8.
-- Later changes go in V2+, never edit this file.
--
-- Rules: every table is InnoDB utf8mb4_unicode_520_ci (case-insensitive), times are DATETIME(6) holding UTC
-- (the connection sets time_zone = '+00:00'), and case-sensitive keys (legacy ids, token and code hashes,
-- device tokens, chat client ids, cart and order item colour/size) use utf8mb4_bin. Foreign keys are declared at table level because
-- MariaDB and MySQL ignore an inline REFERENCES clause.

-- 6.1 Users and devices
CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id     VARCHAR(128) COLLATE utf8mb4_bin,
    name          VARCHAR(255) NOT NULL,
    email         VARCHAR(320) NOT NULL,
    password_hash VARCHAR(100),
    phone         VARCHAR(64),
    address       VARCHAR(512),
    image_url     VARCHAR(1024),
    role          VARCHAR(16) NOT NULL DEFAULT 'USER',
    status        VARCHAR(16) NOT NULL DEFAULT 'OFFLINE',
    last_seen_at  DATETIME(6),
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_users_legacy_id (legacy_id),
    -- The _ci collation makes this case-insensitive, as lower(email) did.
    UNIQUE KEY uq_users_email (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ONLINE', 'OFFLINE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE device_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    token      VARCHAR(512) COLLATE utf8mb4_bin NOT NULL,
    platform   VARCHAR(32),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_device_tokens_token (token),
    INDEX idx_device_tokens_user (user_id),
    CONSTRAINT fk_device_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE access_tokens (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT NOT NULL,
    token_hash   VARCHAR(100) COLLATE utf8mb4_bin NOT NULL,
    device_name  VARCHAR(255),
    last_used_at DATETIME(6),
    expires_at   DATETIME(6) NOT NULL,
    revoked_at   DATETIME(6),
    UNIQUE KEY uq_access_tokens_token_hash (token_hash),
    INDEX idx_access_tokens_user (user_id),
    CONSTRAINT fk_access_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE password_reset_codes (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    code_hash  VARCHAR(100) COLLATE utf8mb4_bin NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    attempts   INT NOT NULL DEFAULT 0,
    INDEX idx_password_reset_codes_user (user_id),
    CONSTRAINT fk_password_reset_codes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

-- 6.2 Catalog
CREATE TABLE parent_categories (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id  VARCHAR(128) COLLATE utf8mb4_bin,
    name       VARCHAR(255) NOT NULL,
    image_url  VARCHAR(1024),
    sort_order INT NOT NULL DEFAULT 0,
    UNIQUE KEY uq_parent_categories_legacy_id (legacy_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE child_categories (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id VARCHAR(128) COLLATE utf8mb4_bin,
    parent_id BIGINT NOT NULL,
    name      VARCHAR(255) NOT NULL,
    image_url VARCHAR(1024),
    UNIQUE KEY uq_child_categories_legacy_id (legacy_id),
    INDEX idx_child_categories_parent (parent_id),
    CONSTRAINT fk_child_categories_parent FOREIGN KEY (parent_id)
        REFERENCES parent_categories (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE trademarks (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id VARCHAR(128) COLLATE utf8mb4_bin,
    name      VARCHAR(255) NOT NULL,
    image_url VARCHAR(1024),
    UNIQUE KEY uq_trademarks_legacy_id (legacy_id),
    UNIQUE KEY uq_trademarks_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE products (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id         VARCHAR(128) COLLATE utf8mb4_bin,
    seller_id         BIGINT NOT NULL,
    child_category_id BIGINT NOT NULL,
    trademark_id      BIGINT,
    name              VARCHAR(255) NOT NULL,
    -- MEDIUMTEXT: the API allows up to 20 000 characters, more than TEXT's 65 535 bytes in utf8mb4.
    description_html  MEDIUMTEXT,
    price             DECIMAL(12,2) NOT NULL,
    last_price        DECIMAL(12,2) NOT NULL,
    discount          DECIMAL(5,2) NOT NULL DEFAULT 0,
    -- "condition" is a reserved word; the JSON field is still "condition".
    product_condition VARCHAR(16) NOT NULL,
    keywords          TEXT,
    avg_rating        DECIMAL(3,2) NOT NULL DEFAULT 0,
    rating_count      INT NOT NULL DEFAULT 0,
    created_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at        DATETIME(6) NULL,
    UNIQUE KEY uq_products_legacy_id (legacy_id),
    INDEX idx_products_child_category (child_category_id),
    INDEX idx_products_seller (seller_id),
    INDEX idx_products_trademark (trademark_id),
    INDEX idx_products_discount (discount DESC),
    -- A seller's live (deleted_at IS NULL) products, newest first; replaces PostgreSQL's partial index.
    INDEX idx_products_live (seller_id, deleted_at, created_at),
    CONSTRAINT ck_products_price CHECK (price >= 0),
    CONSTRAINT ck_products_last_price CHECK (last_price >= 0),
    CONSTRAINT ck_products_condition CHECK (product_condition IN ('NEW', 'USED')),
    CONSTRAINT fk_products_seller FOREIGN KEY (seller_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_products_child_category FOREIGN KEY (child_category_id)
        REFERENCES child_categories (id) ON DELETE RESTRICT,
    CONSTRAINT fk_products_trademark FOREIGN KEY (trademark_id) REFERENCES trademarks (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE product_images (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    url        VARCHAR(1024) NOT NULL,
    position   INT NOT NULL DEFAULT 0,
    INDEX idx_product_images_product (product_id),
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE product_colors (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    name       VARCHAR(64) NOT NULL,
    hex        VARCHAR(16),
    position   INT NOT NULL DEFAULT 0,
    INDEX idx_product_colors_product (product_id),
    CONSTRAINT fk_product_colors_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE product_sizes (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    label      VARCHAR(64) NOT NULL,
    position   INT NOT NULL DEFAULT 0,
    INDEX idx_product_sizes_product (product_id),
    CONSTRAINT fk_product_sizes_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE product_ratings (
    product_id BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    stars      SMALLINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (product_id, user_id),
    INDEX idx_product_ratings_user (user_id),
    CONSTRAINT ck_product_ratings_stars CHECK (stars BETWEEN 1 AND 5),
    CONSTRAINT fk_product_ratings_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_ratings_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE product_comments (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    body       TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    legacy_id  VARCHAR(128) COLLATE utf8mb4_bin,
    UNIQUE KEY uq_product_comments_legacy_id (legacy_id),
    INDEX idx_product_comments_product (product_id, created_at DESC),
    INDEX idx_product_comments_user (user_id),
    CONSTRAINT fk_product_comments_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_comments_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE favorites (
    user_id    BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, product_id),
    INDEX idx_favorites_product (product_id),
    CONSTRAINT fk_favorites_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_favorites_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE recent_searches (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    query       VARCHAR(255) NOT NULL,
    searched_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_recent_searches_user (user_id, searched_at DESC),
    CONSTRAINT fk_recent_searches_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE advertisements (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id  VARCHAR(128) COLLATE utf8mb4_bin,
    text       TEXT,
    image_url  VARCHAR(1024),
    created_by BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_advertisements_legacy_id (legacy_id),
    INDEX idx_advertisements_created_by (created_by),
    CONSTRAINT fk_advertisements_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

-- 6.3 Cart and orders
CREATE TABLE cart_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity   INT NOT NULL,
    -- Variant keys compare case-sensitively, as in PostgreSQL and the checkout's Java equals().
    color      VARCHAR(64) COLLATE utf8mb4_bin NOT NULL DEFAULT '',
    size       VARCHAR(64) COLLATE utf8mb4_bin NOT NULL DEFAULT '',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_cart_items_line (user_id, product_id, color, size),
    INDEX idx_cart_items_product (product_id),
    CONSTRAINT ck_cart_items_quantity CHECK (quantity >= 1),
    CONSTRAINT fk_cart_items_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_items_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE orders (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id      VARCHAR(128) COLLATE utf8mb4_bin,
    buyer_id       BIGINT NOT NULL,
    seller_id      BIGINT NOT NULL,
    status         VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    recipient_name VARCHAR(255) NOT NULL,
    phone          VARCHAR(64) NOT NULL,
    alt_phone      VARCHAR(64),
    address        VARCHAR(512) NOT NULL,
    latitude       DOUBLE,
    longitude      DOUBLE,
    total          DECIMAL(12,2) NOT NULL,
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    decided_at     DATETIME(6),
    UNIQUE KEY uq_orders_legacy_id (legacy_id),
    INDEX idx_orders_seller_status_created (seller_id, status, created_at),
    INDEX idx_orders_buyer_created (buyer_id, created_at),
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING', 'ACCEPTED', 'CANCELLED')),
    CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_seller FOREIGN KEY (seller_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE order_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity   INT NOT NULL,
    unit_price DECIMAL(12,2) NOT NULL,
    -- Variant keys compare case-sensitively, as in PostgreSQL and the checkout's Java equals().
    color      VARCHAR(64) COLLATE utf8mb4_bin NOT NULL DEFAULT '',
    size       VARCHAR(64) COLLATE utf8mb4_bin NOT NULL DEFAULT '',
    INDEX idx_order_items_order (order_id),
    INDEX idx_order_items_product (product_id),
    CONSTRAINT ck_order_items_quantity CHECK (quantity >= 1),
    CONSTRAINT ck_order_items_unit_price CHECK (unit_price >= 0),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

-- 6.4 Chat and stories
-- No CHECK (user_a_id < user_b_id): MySQL 8 rejects a CHECK on columns used by a cascading foreign key.
-- ChatService always stores the pair ordered.
CREATE TABLE conversations (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_a_id       BIGINT NOT NULL,
    user_b_id       BIGINT NOT NULL,
    last_message_at DATETIME(6),
    UNIQUE KEY uq_conversations_pair (user_a_id, user_b_id),
    INDEX idx_conversations_user_b (user_b_id),
    -- Conversation list: a user's conversations, newest activity first.
    INDEX idx_conversations_user_a_last (user_a_id, last_message_at DESC),
    INDEX idx_conversations_user_b_last (user_b_id, last_message_at DESC),
    CONSTRAINT fk_conversations_user_a FOREIGN KEY (user_a_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_conversations_user_b FOREIGN KEY (user_b_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE messages (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id       VARCHAR(128) COLLATE utf8mb4_bin,
    conversation_id BIGINT NOT NULL,
    sender_id       BIGINT NOT NULL,
    type            VARCHAR(16) NOT NULL,
    body            TEXT,
    media_url       VARCHAR(1024),
    reply_to_id     BIGINT,
    deleted_at      DATETIME(6),
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    -- Client-generated ids make a retried send idempotent per sender. NULLs never collide.
    client_id       VARCHAR(64) COLLATE utf8mb4_bin,
    UNIQUE KEY uq_messages_legacy_id (legacy_id),
    UNIQUE KEY uq_messages_sender_client_id (sender_id, client_id),
    INDEX idx_messages_conversation_id (conversation_id, id DESC),
    INDEX idx_messages_sender (sender_id),
    INDEX idx_messages_reply_to (reply_to_id),
    CONSTRAINT ck_messages_type
        CHECK (type IN ('TEXT', 'IMAGE', 'VIDEO', 'VOICE', 'FILE', 'CONTACT', 'LOCATION')),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id)
        REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_messages_reply_to FOREIGN KEY (reply_to_id) REFERENCES messages (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE conversation_reads (
    conversation_id      BIGINT NOT NULL,
    user_id              BIGINT NOT NULL,
    last_read_message_id BIGINT,
    PRIMARY KEY (conversation_id, user_id),
    INDEX idx_conversation_reads_user (user_id),
    INDEX idx_conversation_reads_message (last_read_message_id),
    CONSTRAINT fk_conversation_reads_conversation FOREIGN KEY (conversation_id)
        REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT fk_conversation_reads_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_conversation_reads_message FOREIGN KEY (last_read_message_id)
        REFERENCES messages (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE stories (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    image_url  VARCHAR(1024) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at DATETIME(6) NOT NULL,
    INDEX idx_stories_user (user_id),
    INDEX idx_stories_expires (expires_at),
    CONSTRAINT fk_stories_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

-- 6.5 Groups (social). "groups" is reserved in MySQL 8, hence community_groups.
CREATE TABLE community_groups (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id  VARCHAR(128) COLLATE utf8mb4_bin,
    owner_id   BIGINT NOT NULL,
    name       VARCHAR(255) NOT NULL,
    details    TEXT,
    image_url  VARCHAR(1024),
    cover_url  VARCHAR(1024),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_community_groups_legacy_id (legacy_id),
    INDEX idx_groups_owner (owner_id),
    CONSTRAINT fk_community_groups_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE posts (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_id  VARCHAR(128) COLLATE utf8mb4_bin,
    group_id   BIGINT NOT NULL,
    author_id  BIGINT NOT NULL,
    body       TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_posts_legacy_id (legacy_id),
    INDEX idx_posts_group_created (group_id, created_at DESC),
    INDEX idx_posts_author (author_id),
    CONSTRAINT fk_posts_group FOREIGN KEY (group_id) REFERENCES community_groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_posts_author FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE post_media (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id  BIGINT NOT NULL,
    url      VARCHAR(1024) NOT NULL,
    type     VARCHAR(16) NOT NULL,
    position INT NOT NULL DEFAULT 0,
    INDEX idx_post_media_post (post_id),
    CONSTRAINT ck_post_media_type CHECK (type IN ('IMAGE', 'VIDEO')),
    CONSTRAINT fk_post_media_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE post_reactions (
    post_id  BIGINT NOT NULL,
    user_id  BIGINT NOT NULL,
    reaction VARCHAR(16) NOT NULL,
    PRIMARY KEY (post_id, user_id),
    INDEX idx_post_reactions_user (user_id),
    CONSTRAINT ck_post_reactions_reaction CHECK (reaction IN ('LIKE', 'LOVE', 'HAHA', 'WOW', 'SAD', 'ANGRY')),
    CONSTRAINT fk_post_reactions_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_reactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE post_comments (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id           BIGINT NOT NULL,
    user_id           BIGINT NOT NULL,
    parent_comment_id BIGINT,
    body              TEXT NOT NULL,
    created_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    legacy_id         VARCHAR(128) COLLATE utf8mb4_bin,
    UNIQUE KEY uq_post_comments_legacy_id (legacy_id),
    INDEX idx_post_comments_post (post_id, created_at),
    INDEX idx_post_comments_user (user_id),
    INDEX idx_post_comments_parent (parent_comment_id),
    CONSTRAINT fk_post_comments_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_comments_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_comments_parent FOREIGN KEY (parent_comment_id)
        REFERENCES post_comments (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

CREATE TABLE comment_likes (
    comment_id BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    PRIMARY KEY (comment_id, user_id),
    INDEX idx_comment_likes_user (user_id),
    CONSTRAINT fk_comment_likes_comment FOREIGN KEY (comment_id) REFERENCES post_comments (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_likes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;

-- 6.6 Files
CREATE TABLE uploads (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id     BIGINT NOT NULL,
    url          VARCHAR(1024) NOT NULL,
    content_type VARCHAR(128),
    size_bytes   BIGINT,
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_uploads_owner (owner_id),
    CONSTRAINT fk_uploads_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_520_ci;
