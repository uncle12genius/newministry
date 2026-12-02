package com.ministry.api.security.service;

import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MinistryUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public MinistryUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findWithRolesAndPermissionsByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User account not found"));
        return new AuthenticatedUser(user);
    }
}
