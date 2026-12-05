ALTER TABLE poker_rounds
    ADD COLUMN winning_hand_category VARCHAR(20),
    ADD COLUMN winning_points BIGINT;

CREATE TABLE community_cards (
    id BIGSERIAL PRIMARY KEY,
    round_id BIGINT NOT NULL REFERENCES poker_rounds(id) ON DELETE CASCADE,
    suit VARCHAR(15) NOT NULL,
    rank VARCHAR(15) NOT NULL,
    board_order INT NOT NULL,
    UNIQUE (round_id, suit, rank),
    UNIQUE (round_id, board_order)
);

CREATE TABLE round_winners (
    id BIGSERIAL PRIMARY KEY,
    round_id BIGINT NOT NULL REFERENCES poker_rounds(id) ON DELETE CASCADE,
    player_id BIGINT NOT NULL REFERENCES players(id),
    UNIQUE (round_id, player_id)
);
