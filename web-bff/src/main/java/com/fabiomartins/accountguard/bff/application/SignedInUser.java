package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.TokenSession;

public record SignedInUser(UserProfile profile, TokenSession tokens) {
}
