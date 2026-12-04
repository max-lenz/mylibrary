package com.mylibrary.dto.book;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class NewBookPayloadValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<ConstraintViolation<NewBookPayload>> validate(NewBookPayload payload) {
        return validator.validate(payload);
    }

    private NewBookPayload withIsbn(String isbn) {
        return new NewBookPayload("Clean Code", "Robert C. Martin", isbn, 2008, 3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0306406152", "030640615X", "9780134685991"})
    void validIsbn_hasNoViolations(String isbn) {
        assertThat(validate(withIsbn(isbn))).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "123", "12345678901", "123456789012",
            "12345678901234", "abcdefghij", "030640615x"})
    void invalidIsbn_hasViolations(String isbn) {
        assertThat(validate(withIsbn(isbn))).isNotEmpty();
    }

    @Test
    void publicationYearBefore1450_isRejected() {
        NewBookPayload payload = new NewBookPayload(
                "Old Book", "Unknown", "9780134685991", 1449, 1);

        Set<ConstraintViolation<NewBookPayload>> violations = validate(payload);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString())
                .isEqualTo("publicationYear");
    }

    @Test
    void zeroCopies_isRejected() {
        NewBookPayload payload = new NewBookPayload(
                "Clean Code", "Robert C. Martin", "9780134685991", 2008, 0);

        Set<ConstraintViolation<NewBookPayload>> violations = validate(payload);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString())
                .isEqualTo("totalCopies");
    }

    @Test
    void blankTitle_isRejected() {
        NewBookPayload payload = new NewBookPayload(
                " ", "Robert C. Martin", "9780134685991", 2008, 3);

        Set<ConstraintViolation<NewBookPayload>> violations = validate(payload);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString())
                .isEqualTo("title");
    }
}