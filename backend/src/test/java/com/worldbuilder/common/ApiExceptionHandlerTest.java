package com.worldbuilder.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void dataIntegrityViolationMapsToConflict() {
        var problem = handler.handleDataIntegrity(
                new DataIntegrityViolationException("Duplicate entry for key uk_users_email"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
    }

    @Test
    void badRequestExceptionMapsTo400() {
        var problem = handler.handleBadRequest(new BadRequestException("参数不合法"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }
}
