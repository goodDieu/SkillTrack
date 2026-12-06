package com.skilltrack.ui;

import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.DemarcheResultat;

/** Translated labels for challenge statuses and step results. */
final class ChallengeTexts {
  private ChallengeTexts() {}

  static String status(DefiStatut status) {
    String key =
        switch (status) {
          case OUVERT -> "open";
          case EN_COURS -> "inprogress";
          case RÉSOLU -> "resolved";
          case ABANDONNÉ -> "abandoned";
        };
    return Messages.get("challenge.status." + key);
  }

  static String result(DemarcheResultat result) {
    String key =
        switch (result) {
          case ÉCHEC -> "failure";
          case PARTIEL -> "partial";
          case SUCCÈS -> "success";
        };
    return Messages.get("challenge.result." + key);
  }
}
