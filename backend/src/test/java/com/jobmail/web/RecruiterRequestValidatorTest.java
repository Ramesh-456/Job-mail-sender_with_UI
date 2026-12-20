package com.jobmail.web;

import com.jobmail.exception.RequestValidationException;
import com.jobmail.model.Recruiter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RecruiterRequestValidatorTest {

    private static SendMailRequest request(SendMailRequest.RecruiterInput... rows) {
        return new SendMailRequest(List.of(rows), false);
    }

    @Test
    void trimsAndLowerCasesEmail() {
        List<Recruiter> result = RecruiterRequestValidator.validate(
                request(new SendMailRequest.RecruiterInput(" Ann ", " TCS ", "  Ann@TCS.com ")));

        assertEquals(new Recruiter("Ann", "TCS", "ann@tcs.com"), result.get(0));
    }

    @Test
    void reportsEveryProblemWithRowIndex() {
        RequestValidationException e = assertThrows(RequestValidationException.class,
                () -> RecruiterRequestValidator.validate(request(
                        new SendMailRequest.RecruiterInput("A", "X", "a@x.com"),
                        new SendMailRequest.RecruiterInput("B", "Y", "not-an-email"),
                        new SendMailRequest.RecruiterInput("C", "Z", "A@x.com"),
                        new SendMailRequest.RecruiterInput("D", "Bad\nCompany", ""))));

        assertEquals(List.of(1, 2, 3, 3), e.getIssues().stream().map(i -> i.index()).toList());
    }

    @Test
    void rejectsEmptyList() {
        assertThrows(RequestValidationException.class,
                () -> RecruiterRequestValidator.validate(new SendMailRequest(List.of(), false)));
        assertThrows(RequestValidationException.class, () -> RecruiterRequestValidator.validate(null));
    }
}
