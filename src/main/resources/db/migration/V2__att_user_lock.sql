CREATE TABLE att_user_lock (
    tenant_id INTEGER NOT NULL,
    user_id   INTEGER NOT NULL,
    CONSTRAINT pk_att_user_lock PRIMARY KEY (tenant_id, user_id)
);
