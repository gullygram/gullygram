CREATE TABLE circle_broadcast (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL,
    sender_id UUID NOT NULL,
    content VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_broadcast_circle FOREIGN KEY (circle_id) REFERENCES circles(id),
    CONSTRAINT fk_broadcast_sender FOREIGN KEY (sender_id) REFERENCES users(id)
);

CREATE INDEX idx_circle_broadcast_circle_id ON circle_broadcast(circle_id);
