package com.worldbuilder.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import com.worldbuilder.auth.AuthDtos.LoginRequest;
import com.worldbuilder.auth.AuthDtos.RegisterRequest;
import com.worldbuilder.auth.AuthDtos.UserDto;
import com.worldbuilder.common.BadRequestException;
import com.worldbuilder.common.ConflictException;
import com.worldbuilder.user.User;
import com.worldbuilder.user.UserMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final Clock clock;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    public AuthService(UserMapper userMapper,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       Clock clock) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.clock = clock;
    }

    public UserDto register(RegisterRequest request,
                            HttpServletRequest httpRequest,
                            HttpServletResponse httpResponse) {
        String email = request.email().trim();
        requirePasswordFitsBcrypt(request.password());
        if (userMapper.existsByEmail(email)) {
            throw new ConflictException("该邮箱已注册");
        }
        User user = new User(email, passwordEncoder.encode(request.password()), request.displayName().trim());
        LocalDateTime now = LocalDateTime.now(clock);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);

        // Log the fresh account in so the SPA lands on the home page directly.
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));
        establishSession(authentication, httpRequest, httpResponse);
        return toDto(user);
    }

    public UserDto login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        requirePasswordFitsBcrypt(request.password());
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password()));
        establishSession(authentication, httpRequest, httpResponse);
        return toDto((UserPrincipal) authentication.getPrincipal());
    }

    private void establishSession(Authentication authentication,
                                  HttpServletRequest httpRequest,
                                  HttpServletResponse httpResponse) {
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        // Ensure a session exists and rotate its id to prevent session fixation.
        httpRequest.getSession(true);
        httpRequest.changeSessionId();
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
    }

    public void logout() {
        SecurityContextHolder.clearContext();
    }

    public Optional<UserDto> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return Optional.empty();
        }
        return Optional.of(toDto(principal));
    }

    private static void requirePasswordFitsBcrypt(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("密码过长（最多 72 字节）");
        }
    }

    private static UserDto toDto(User user) {
        return new UserDto(user.getId(), user.getEmail(), user.getDisplayName());
    }

    private static UserDto toDto(UserPrincipal principal) {
        return new UserDto(principal.getId(), principal.getEmail(), principal.getDisplayName());
    }
}
