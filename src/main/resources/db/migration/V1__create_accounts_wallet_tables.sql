-- =========================================
-- V1: Account and Staff Tables
-- =========================================

CREATE TABLE account_holder (
                                id UUID PRIMARY KEY,
                                holder_type VARCHAR(10) NOT NULL,
                                full_name VARCHAR(100) NOT NULL,
                                phone VARCHAR(20) NOT NULL UNIQUE,
                                status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
                                blocked_until TIMESTAMP,
                                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                CONSTRAINT chk_holder_type
                                    CHECK (holder_type IN ('CUSTOMER', 'AGENT', 'SYSTEM')),

                                CONSTRAINT chk_account_status
                                    CHECK (status IN ('ACTIVE', 'BLOCKED'))
);

-- =========================================
-- Customer
-- =========================================

CREATE TABLE customer (
                          account_holder_id UUID PRIMARY KEY,
                          email VARCHAR(150) NOT NULL UNIQUE,
                          password_hash VARCHAR(255) NOT NULL,
                          verification_level VARCHAR(10) NOT NULL DEFAULT 'BASIC',

                          CONSTRAINT fk_customer_account_holder
                              FOREIGN KEY (account_holder_id)
                                  REFERENCES account_holder(id),

                          CONSTRAINT chk_verification_level
                              CHECK (verification_level IN ('BASIC', 'VERIFIED'))
);

-- =========================================
-- Agent
-- =========================================

CREATE TABLE agent (
                       account_holder_id UUID PRIMARY KEY,
                       agent_code VARCHAR(30) NOT NULL UNIQUE,

                       CONSTRAINT fk_agent_account_holder
                           FOREIGN KEY (account_holder_id)
                               REFERENCES account_holder(id)
);

-- =========================================
-- Staff User
-- =========================================

CREATE TABLE staff_user (
                            id UUID PRIMARY KEY,
                            username VARCHAR(50) NOT NULL UNIQUE,
                            password_hash VARCHAR(255) NOT NULL,
                            role VARCHAR(10) NOT NULL,
                            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                            CONSTRAINT chk_staff_role
                                CHECK (role IN ('ADMIN', 'SUPPORT'))
);

-- =========================================
-- Staff Permissions
-- =========================================

CREATE TABLE staff_permission (
                                  staff_user_id UUID NOT NULL,
                                  permission_code VARCHAR(60) NOT NULL,
                                  granted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                  CONSTRAINT pk_staff_permission
                                      PRIMARY KEY (staff_user_id, permission_code),

                                  CONSTRAINT fk_permission_staff
                                      FOREIGN KEY (staff_user_id)
                                          REFERENCES staff_user(id)
);