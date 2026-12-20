package com.fabiomartins.accountguard.device.domain;

import java.time.Duration;

/**
 * Counters read before a login attempt is checked.
 *
 * @param deviceAge            time since the device was first identified
 * @param deviceFailures       failed logins from the device in the short window
 * @param deviceAccounts       distinct accounts tried from the device in the long window
 * @param networkFailures      failed logins from the IP address in the short window
 * @param networkAccounts      distinct accounts tried from the IP address in the long window
 * @param accountFailures      failed logins for the target account in the short window
 * @param recentlyReidentified device recovered from its fingerprint, without a valid cookie
 */
public record ReputationSignals(
        Duration deviceAge,
        boolean recentlyReidentified,
        long deviceFailures,
        long deviceAccounts,
        long networkFailures,
        long networkAccounts,
        long accountFailures
) {
}
