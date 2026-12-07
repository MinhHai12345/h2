ALTER TABLE match_prediction_snapshots
    ADD COLUMN predicted_home_xg DECIMAL(12, 6) NULL AFTER away_win_probability,
    ADD COLUMN predicted_away_xg DECIMAL(12, 6) NULL AFTER predicted_home_xg,
    ADD COLUMN home_goal_absolute_error DECIMAL(12, 8) NULL AFTER log_loss,
    ADD COLUMN away_goal_absolute_error DECIMAL(12, 8) NULL AFTER home_goal_absolute_error,
    ADD COLUMN home_goal_log_loss DECIMAL(14, 10) NULL AFTER away_goal_absolute_error,
    ADD COLUMN away_goal_log_loss DECIMAL(14, 10) NULL AFTER home_goal_log_loss;
