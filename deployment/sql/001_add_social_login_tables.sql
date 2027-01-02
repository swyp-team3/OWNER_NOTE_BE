-- 자동 스키마 갱신을 사용하지 않는 DB에 소셜 로그인 테이블을 추가할 때 사용합니다.
-- 회원 정보는 기존 member 테이블을 사용합니다.

CREATE TABLE IF NOT EXISTS auth_session (
    auth_session_id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    access_token_hash VARCHAR(64) NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    access_token_expires_at DATETIME(6) NOT NULL,
    refresh_token_expires_at DATETIME(6) NOT NULL,
    ended_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (auth_session_id),
    CONSTRAINT uk_auth_session_access_token_hash UNIQUE (access_token_hash),
    CONSTRAINT uk_auth_session_refresh_token_hash UNIQUE (refresh_token_hash)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS used_refresh_token (
    used_refresh_token_id BIGINT NOT NULL AUTO_INCREMENT,
    auth_session_id BIGINT NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    PRIMARY KEY (used_refresh_token_id),
    CONSTRAINT uk_used_refresh_token_refresh_token_hash UNIQUE (refresh_token_hash)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS apple_login_challenge (
    challenge_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nonce VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    PRIMARY KEY (challenge_id)
) ENGINE = InnoDB;
