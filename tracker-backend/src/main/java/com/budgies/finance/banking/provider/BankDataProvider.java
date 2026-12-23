package com.budgies.finance.banking.provider;

public interface BankDataProvider {

    String providerName();

    void requireConfigured();

    String createUser(String email);

    BankAuthLink createAuthLink(String externalUserId, String mobile);

    BankSnapshot fetchSnapshot(String externalUserId);

    void deleteUser(String externalUserId);
}
