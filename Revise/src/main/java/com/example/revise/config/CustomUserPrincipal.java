package com.example.revise.config;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;

// UserDetails toi gian - chi can username + authorities de Spring Security biet "ai dang goi,
// duoc lam gi". getPassword() tra null vi khong bao gio can so sanh lai password o day (JWT da
// tu xac thuc xong roi, xem JwtAuthFilter) - cac isXxx() luon true vi chua co tinh nang
// khoa/disable tai khoan o Module 1 nay.
@Getter
@AllArgsConstructor
public class CustomUserPrincipal implements UserDetails {

    private final String username;
    private final Collection<? extends GrantedAuthority> authorities;

    @Override
    public String getPassword() { return null; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return true; }
}
