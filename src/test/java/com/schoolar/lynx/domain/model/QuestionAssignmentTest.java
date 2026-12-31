package com.schoolar.lynx.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class QuestionAssignmentTest {

    @Test
    void shouldCloseAtOwnDeadline_whenDeadlineIsSet() {
        QuestionAssignment assignment = assignment(LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusDays(30));

        assertTrue(assignment.isClosed());
        assertFalse(assignment.isOpen());
    }

    @Test
    void shouldFollowClassEndDate_whenThereIsNoDeadline() {
        LocalDateTime classEnd = LocalDateTime.now().plusDays(30);
        QuestionAssignment assignment = assignment(null, classEnd);

        assertEquals(classEnd, assignment.effectiveDeadline());
        assertTrue(assignment.isOpen());
    }

    @Test
    void shouldClose_whenThereIsNoDeadlineAndClassHasEnded() {
        QuestionAssignment assignment = assignment(null, LocalDateTime.now().minusDays(1));

        assertTrue(assignment.isClosed());
    }

    @Test
    void shouldStayOpen_whenNeitherListNorClassHasEndDate() {
        QuestionAssignment assignment = assignment(null, null);

        assertNull(assignment.effectiveDeadline());
        assertTrue(assignment.isOpen());
        assertFalse(assignment.isClosed());
    }

    private QuestionAssignment assignment(LocalDateTime availableUntil, LocalDateTime classEndDate) {
        return QuestionAssignment.builder()
                .courseClass(CourseClass.builder().endDate(classEndDate).build())
                .availableFrom(LocalDateTime.now().minusDays(1))
                .availableUntil(availableUntil)
                .build();
    }
}
