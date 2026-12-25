package com.bnmit.cafe.security;

import com.bnmit.cafe.model.UserAccount;
import com.bnmit.cafe.repository.UserAccountRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CafeUserDetailsService implements UserDetailsService {

    private final UserAccountRepository userAccountRepository;

    public CafeUserDetailsService(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String trimmed = identifier == null ? "" : identifier.trim();
        UserAccount user = userAccountRepository
                .findByEmailIgnoreCaseOrUsernameIgnoreCase(trimmed, trimmed)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email/username or password"));
        return new CafeUserPrincipal(user);
    }
}
