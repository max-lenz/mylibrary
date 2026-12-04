CREATE TABLE users (
    id       BIGSERIAL    PRIMARY KEY,
    username VARCHAR(50)  NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role     VARCHAR(20)  NOT NULL,
    enabled  BOOLEAN      NOT NULL DEFAULT true
);

INSERT INTO users (username, password, role, enabled) VALUES
('admin',     '${admin_password_hash}',     'ROLE_ADMIN',     true),
('librarian', '${librarian_password_hash}', 'ROLE_LIBRARIAN', true);