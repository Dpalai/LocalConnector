
package com.localconnector.localconnector.user.repository;

import com.localconnector.localconnector.user.entity.AccountStatus;
import com.localconnector.localconnector.user.entity.UserRole;

import java.util.UUID;

public interface UserAuthenticationDetails {

    UUID getId();

    String getNormalizedEmail();

    String getPasswordHash();

    AccountStatus getAccountStatus();

    UserRole getRole();
}
