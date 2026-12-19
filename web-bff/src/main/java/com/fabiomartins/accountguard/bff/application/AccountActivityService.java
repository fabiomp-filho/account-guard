package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.KnownDevice;
import com.fabiomartins.accountguard.bff.infrastructure.client.LoginActivity;
import com.fabiomartins.accountguard.bff.infrastructure.client.RiskServiceClient;
import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AccountActivityService {

    private final AuthServiceClient authServiceClient;
    private final RiskServiceClient riskServiceClient;

    public AccountActivityService(AuthServiceClient authServiceClient, RiskServiceClient riskServiceClient) {
        this.authServiceClient = authServiceClient;
        this.riskServiceClient = riskServiceClient;
    }

    public UserProfile profile(String accessToken) {
        return authServiceClient.profile(accessToken);
    }

    public List<LoginActivity> recentLogins(String accessToken, int limit) {
        return riskServiceClient.recentLogins(accessToken, limit);
    }

    public List<KnownDevice> devices(String accessToken) {
        return riskServiceClient.devices(accessToken);
    }
}
