CREATE TABLE orders (
                        order_id VARCHAR(100) PRIMARY KEY,
                        quantity INTEGER NOT NULL,
                        created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);