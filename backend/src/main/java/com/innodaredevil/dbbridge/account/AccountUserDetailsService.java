package com.innodaredevil.dbbridge.account;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AccountUserDetailsService implements UserDetailsService {
    private final JdbcTemplate jdbcTemplate;

    public AccountUserDetailsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        List<UserDetails> users = jdbcTemplate.query(
            "SELECT username, password_hash, enabled, role "
                + "FROM application_accounts WHERE username = ?",
            (result, row) -> User.withUsername(result.getString("username"))
                .password(result.getString("password_hash"))
                .disabled(!result.getBoolean("enabled"))
                .roles(result.getString("role"))
                .build(),
            username
        );
        if (users.isEmpty()) {
            throw new UsernameNotFoundException("Unknown application account");
        }
        return users.get(0);
    }
}
