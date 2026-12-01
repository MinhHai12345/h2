package com.h2football.module.provider.sofascore;

import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreUrlBuilder {
  private static final String BASE_URL = "https://www.sofascore.com";
  private static final String SPORT_SLUG = "football";
  private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
  private static final Pattern ID_PATTERN = Pattern.compile("[0-9]+");

  public String buildTournamentSeasonUrl(
      String categorySlug, String tournamentSlug, String tournamentId, String seasonId) {
    return BASE_URL
        + "/"
        + SPORT_SLUG
        + "/tournament/"
        + validateSlug(categorySlug, "categorySlug")
        + "/"
        + validateSlug(tournamentSlug, "tournamentSlug")
        + "/"
        + validateId(tournamentId, "tournamentId")
        + "#id:"
        + validateId(seasonId, "seasonId");
  }

  private String validateSlug(String value, String field) {
    if (value == null || !SLUG_PATTERN.matcher(value).matches()) {
      throw new IllegalArgumentException(field + " must be a valid SofaScore slug");
    }
    return value;
  }

  private String validateId(String value, String field) {
    if (value == null || !ID_PATTERN.matcher(value).matches() || "0".equals(value)) {
      throw new IllegalArgumentException(field + " must be a positive numeric ID");
    }
    return value;
  }
}
