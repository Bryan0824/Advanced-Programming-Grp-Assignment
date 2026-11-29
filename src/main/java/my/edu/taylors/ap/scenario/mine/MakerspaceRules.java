package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.config.GroupProfile;

/**
 * Group 2 seeded house-rule parameters in integer units (hours and sen — never double for money).
 */
public record MakerspaceRules(
        int standardHours,
        int oddIdBonusHours,
        int printer3dHours,
        int maxActiveLoans,
        int lateFeeSenPerHour,
        int lateFeeCapSen
) {
    /** Builds rules from the group's seeded profile (Group 2: B=48, C=3, F=45). */
    public static MakerspaceRules fromProfile(GroupProfile profile) {
        return new MakerspaceRules(
                profile.param("B"),
                12,
                8,
                profile.param("C"),
                profile.param("F"),
                3000
        );
    }

    /** Convenience factory for Group 2 unit tests. */
    public static MakerspaceRules group2Defaults() {
        return new MakerspaceRules(48, 12, 8, 3, 45, 3000);
    }
}