# Competition structure

A Season belongs to one League. A CompetitionStage belongs to one Season; CompetitionRound and CompetitionGroup belong to one Stage. A Match may reference a Stage, Round and Group, but each selected child must belong to the same parent season/stage. A round and group are optional because league fixtures and providers do not always expose this structure.

Provider identifiers, slugs, category slugs and source URLs belong to ExternalIdentity / ProviderEntityAlias, not canonical competition records. Stage, round and group codes are canonical H2 keys, not provider IDs.

Competition stage types are intentionally broad and provider-neutral. Provider-specific labels should be retained in provider observations/aliases and normalized to the canonical type by ingestion mapping.
