package com.schoolar.lynx.specification;

import com.schoolar.lynx.domain.enums.QuestionAuthorFilter;
import com.schoolar.lynx.domain.model.Question;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuestionSpecificationTest {

    @Mock private Root<Question> root;
    @Mock private CriteriaQuery<?> query;
    @Mock private CriteriaBuilder cb;
    @Mock private Path<Object> authorPath;
    @Mock private Path<Object> authorIdPath;
    @Mock private Predicate predicate;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        lenient().when(root.get("author")).thenReturn(authorPath);
        lenient().when(authorPath.get("id")).thenReturn(authorIdPath);
    }

    @Test
    void filterShouldEscapeLikeWildcardsInSearch() {
        QuestionSpecification.filter("50%_Off\\", null, null, null, null, null, null)
                .toPredicate(root, query, cb);

        verify(cb, times(3)).like(any(), eq("%50\\%\\_off\\\\%"), eq('\\'));
    }

    @Test
    void byAuthorShouldNotRestrictWhenFilterIsNull() {
        when(cb.conjunction()).thenReturn(predicate);

        assertSame(predicate, QuestionSpecification.byAuthor(null, userId).toPredicate(root, query, cb));
        verifyNoInteractions(root);
    }

    @Test
    void byAuthorShouldKeepOnlyQuestionsOfTheUserWhenMine() {
        when(cb.equal(authorIdPath, userId)).thenReturn(predicate);

        assertSame(predicate, QuestionSpecification.byAuthor(QuestionAuthorFilter.MINE, userId).toPredicate(root, query, cb));
    }

    @Test
    void byAuthorShouldExcludeQuestionsOfTheUserWhenOthers() {
        when(cb.notEqual(authorIdPath, userId)).thenReturn(predicate);

        assertSame(predicate, QuestionSpecification.byAuthor(QuestionAuthorFilter.OTHERS, userId).toPredicate(root, query, cb));
    }
}
