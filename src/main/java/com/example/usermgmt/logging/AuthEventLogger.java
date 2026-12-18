package com.example.usermgmt.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.stereotype.Component;

/** Logs web logins, failed logins and logouts so they show up in Kibana. */
@Component
public class AuthEventLogger {

    private static final Logger log = LoggerFactory.getLogger("security.audit");

    @EventListener
    public void onLogin(InteractiveAuthenticationSuccessEvent e) {
        log.info("Login success: username={}", e.getAuthentication().getName());
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent e) {
        log.warn("Login failed: username={} reason={}", e.getAuthentication().getName(),
                e.getException().getMessage());
    }

    @EventListener
    public void onLogout(LogoutSuccessEvent e) {
        log.info("Logout: username={}", e.getAuthentication().getName());
    }
}
