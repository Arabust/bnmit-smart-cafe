-- =============================================================================
-- BNMIT Smart Cafe - Reference MySQL 8+ DDL Schema
-- Matches PRD Section 8.1 and JPA Entity Mappings
-- Timezone: Asia/Kolkata (IST)
-- =============================================================================

CREATE DATABASE IF NOT EXISTS bnmit_smart_cafe
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE bnmit_smart_cafe;

CREATE TABLE IF NOT EXISTS user_accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(160) NOT NULL UNIQUE,
    username VARCHAR(80) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_user_role CHECK (role IN ('STUDENT', 'STAFF', 'ADMIN'))
);

CREATE TABLE IF NOT EXISTS students (
    student_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    usn VARCHAR(32) NOT NULL UNIQUE,
    department VARCHAR(80),
    phone VARCHAR(20),
    CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES user_accounts(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS staff (
    staff_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    employee_id VARCHAR(40) NOT NULL UNIQUE,
    designation VARCHAR(40) NOT NULL,
    phone VARCHAR(20),
    CONSTRAINT fk_staff_user FOREIGN KEY (user_id) REFERENCES user_accounts(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS admins (
    admin_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    admin_code VARCHAR(40) NOT NULL UNIQUE,
    CONSTRAINT fk_admin_user FOREIGN KEY (user_id) REFERENCES user_accounts(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS categories (
    category_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(80) NOT NULL UNIQUE,
    cuisine_group VARCHAR(60),
    display_order INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS menus (
    menu_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_code VARCHAR(30) NOT NULL UNIQUE,
    menu_name VARCHAR(100) NOT NULL,
    subtitle VARCHAR(180),
    token_prefix VARCHAR(5) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    always_available BOOLEAN NOT NULL DEFAULT FALSE,
    active_days VARCHAR(60) NOT NULL DEFAULT 'MON,TUE,WED,THU,FRI,SAT,SUN',
    pre_order_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS food_items (
    food_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(400),
    price DECIMAL(10,2) NOT NULL,
    availability BOOLEAN NOT NULL DEFAULT TRUE,
    discontinued BOOLEAN NOT NULL DEFAULT FALSE,
    vegetarian BOOLEAN NOT NULL DEFAULT TRUE,
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    prep_time_minutes INT NOT NULL DEFAULT 10,
    image_url VARCHAR(255),
    category_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_food_price CHECK (price >= 0),
    CONSTRAINT fk_food_category FOREIGN KEY (category_id) REFERENCES categories(category_id)
);

CREATE TABLE IF NOT EXISTS menu_items (
    menu_id BIGINT NOT NULL,
    food_id BIGINT NOT NULL,
    PRIMARY KEY (menu_id, food_id),
    CONSTRAINT fk_mi_menu FOREIGN KEY (menu_id) REFERENCES menus(menu_id) ON DELETE CASCADE,
    CONSTRAINT fk_mi_food FOREIGN KEY (food_id) REFERENCES food_items(food_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS time_slots (
    slot_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_id BIGINT NOT NULL,
    service_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    capacity INT NOT NULL,
    reserved_count INT NOT NULL DEFAULT 0,
    next_token_seq INT NOT NULL DEFAULT 0,
    token_prefix VARCHAR(5) NOT NULL,
    order_deadline DATETIME NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_slot_menu_date_start (menu_id, service_date, start_time),
    CONSTRAINT chk_slot_capacity CHECK (capacity > 0 AND reserved_count >= 0 AND reserved_count <= capacity),
    CONSTRAINT fk_slot_menu FOREIGN KEY (menu_id) REFERENCES menus(menu_id)
);

CREATE TABLE IF NOT EXISTS cart_items (
    cart_item_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    food_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    UNIQUE KEY uk_cart_student_food (student_id, food_id),
    CONSTRAINT fk_cart_student FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_food FOREIGN KEY (food_id) REFERENCES food_items(food_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS orders (
    order_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_code VARCHAR(40) NOT NULL UNIQUE,
    student_id BIGINT NOT NULL,
    slot_id BIGINT NOT NULL,
    service_date DATE NOT NULL,
    order_type VARCHAR(20) NOT NULL,
    total_amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(30) NOT NULL,
    special_instructions VARCHAR(400),
    rejection_reason VARCHAR(255),
    cancellation_reason VARCHAR(255),
    placed_at DATETIME NOT NULL,
    accepted_at DATETIME,
    preparing_at DATETIME,
    ready_at DATETIME,
    collected_at DATETIME,
    cancelled_at DATETIME,
    updated_at DATETIME NOT NULL,
    CONSTRAINT fk_order_student FOREIGN KEY (student_id) REFERENCES students(student_id),
    CONSTRAINT fk_order_slot FOREIGN KEY (slot_id) REFERENCES time_slots(slot_id)
);

CREATE TABLE IF NOT EXISTS order_items (
    order_item_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    food_id BIGINT NOT NULL,
    food_name_snapshot VARCHAR(120) NOT NULL,
    unit_price_snapshot DECIMAL(10,2) NOT NULL,
    quantity INT NOT NULL,
    line_total DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_oi_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    CONSTRAINT fk_oi_food FOREIGN KEY (food_id) REFERENCES food_items(food_id)
);

CREATE TABLE IF NOT EXISTS tokens (
    token_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE,
    slot_id BIGINT NOT NULL,
    service_date DATE NOT NULL,
    token_number VARCHAR(20) NOT NULL,
    qr_payload VARCHAR(200) NOT NULL,
    generated_at DATETIME NOT NULL,
    UNIQUE KEY uk_token_slot_number (slot_id, token_number),
    CONSTRAINT fk_token_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    CONSTRAINT fk_token_slot FOREIGN KEY (slot_id) REFERENCES time_slots(slot_id)
);

CREATE TABLE IF NOT EXISTS payments (
    payment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE,
    amount DECIMAL(10,2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    payment_status VARCHAR(25) NOT NULL,
    transaction_ref VARCHAR(80),
    paid_at DATETIME,
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS support_tickets (
    ticket_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_code VARCHAR(32) NOT NULL UNIQUE,
    student_id BIGINT NOT NULL,
    order_id BIGINT,
    category VARCHAR(30) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    assigned_staff_id BIGINT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    resolved_at DATETIME,
    CONSTRAINT fk_ticket_student FOREIGN KEY (student_id) REFERENCES students(student_id),
    CONSTRAINT fk_ticket_order FOREIGN KEY (order_id) REFERENCES orders(order_id),
    CONSTRAINT fk_ticket_staff FOREIGN KEY (assigned_staff_id) REFERENCES staff(staff_id)
);

CREATE TABLE IF NOT EXISTS support_messages (
    message_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    sender_name VARCHAR(120) NOT NULL,
    sender_role VARCHAR(20) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_sm_ticket FOREIGN KEY (ticket_id) REFERENCES support_tickets(ticket_id) ON DELETE CASCADE,
    CONSTRAINT fk_sm_sender FOREIGN KEY (sender_id) REFERENCES user_accounts(id)
);

CREATE TABLE IF NOT EXISTS notifications (
    notification_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    message VARCHAR(500) NOT NULL,
    type VARCHAR(25) NOT NULL,
    related_order_id BIGINT,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES user_accounts(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS email_verification_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token VARCHAR(120) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_evt_user FOREIGN KEY (user_id) REFERENCES user_accounts(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS cafe_settings (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value VARCHAR(500) NOT NULL,
    description VARCHAR(255),
    updated_at DATETIME NOT NULL
);

CREATE INDEX idx_orders_student_placed ON orders(student_id, placed_at);
CREATE INDEX idx_orders_slot_status ON orders(slot_id, status);
CREATE INDEX idx_slots_date_active ON time_slots(service_date, active);
CREATE INDEX idx_notif_user_read ON notifications(user_id, is_read);
