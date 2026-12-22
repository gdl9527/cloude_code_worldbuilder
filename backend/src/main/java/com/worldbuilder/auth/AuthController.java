package com.worldbuilder.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.AuthDtos.LoginRequest;
import com.worldbuilder.auth.AuthDtos.RegisterRequest;
import com.worldbuilder.auth.AuthDtos.UserDto;
import com.worldbuilder.common.NotFoundException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto register(@Valid @RequestBody RegisterRequest request,
                            HttpServletRequest httpRequest,
                            HttpServletResponse httpResponse) {
        return authService.register(request, httpRequest, httpResponse);
    }

    @PostMapping("/login")
    public UserDto login(@Valid @RequestBody LoginRequest request,
                         HttpServletRequest httpRequest,
                         HttpServletResponse httpResponse) {
        return authService.login(request, httpRequest, httpResponse);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        authService.logout();
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @GetMapping("/me")
    public UserDto me() {
        return authService.currentUser()
                .orElseThrow(() -> new NotFoundException("未登录"));
    }

    /**
     * Forces the deferred CSRF token to load so the CsrfFilter writes the XSRF-TOKEN
     * cookie on the response. The frontend reads the cookie and sends it back verbatim
     * in the X-XSRF-TOKEN header.
     */
    @GetMapping("/csrf")
    public void csrf(HttpServletRequest request) {
        var token = (org.springframework.security.web.csrf.CsrfToken)
                request.getAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName());
        if (token != null) {
            token.getToken();
        }
    }
}
