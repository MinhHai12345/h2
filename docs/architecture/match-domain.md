# Match domain

Match owns fixture identity, kickoff, status, score and home/away participants. CompetitionStage, CompetitionRound and CompetitionGroup provide optional structured context; roundName remains a compatibility/display field while providers are migrated to structured references.

MatchPeriod stores score and time boundaries for periods (first half, second half, extra time, penalties). MatchOfficial stores match-level officiating assignments. MatchSubstitution stores normalized player-in/player-out events; MatchIncident remains the provider event timeline and must not be treated as a substitute for typed substitution relations.

MatchLineup and MatchLineupPlayer remain the authoritative lineup snapshot model. Formation remains on MatchLineup to avoid duplicate formation state.
