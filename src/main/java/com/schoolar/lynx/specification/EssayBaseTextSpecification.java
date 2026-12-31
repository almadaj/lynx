package com.schoolar.lynx.specification;

import com.schoolar.lynx.domain.enums.EssayCategory;
import com.schoolar.lynx.domain.enums.EssayRecommendedLevel;
import com.schoolar.lynx.domain.enums.Language;
import com.schoolar.lynx.domain.enums.QuestionAuthorFilter;
import com.schoolar.lynx.domain.model.EssayBaseText;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EssayBaseTextSpecification {

    private EssayBaseTextSpecification() {
    }

    /**
     * Públicos (0), institucionais das instituições do usuário (1) e privados do próprio autor (2).
     * O institucional vale para qualquer papel ativo na instituição, inclusive aluno.
     */
    public static Specification<EssayBaseText> visibleTo(UUID userId, List<UUID> companyIds) {
        return (root, query, cb) -> {
            Predicate publicTexts = cb.equal(root.get("privacy"), 0);

            Predicate ownPrivateTexts = cb.and(
                    cb.equal(root.get("privacy"), 2),
                    cb.equal(root.get("author").get("id"), userId)
            );

            Predicate institutionalTexts = companyIds.isEmpty()
                    ? cb.disjunction()
                    : cb.and(
                    cb.equal(root.get("privacy"), 1),
                    root.get("company").get("id").in(companyIds)
            );

            return cb.or(publicTexts, ownPrivateTexts, institutionalTexts);
        };
    }

    // Mesmo filtro de autoria do banco de questões; sem filtro (null) não restringe.
    public static Specification<EssayBaseText> byAuthor(QuestionAuthorFilter filter, UUID userId) {
        return (root, query, cb) -> {
            if (filter == null) {
                return cb.conjunction();
            }

            return switch (filter) {
                case MINE -> cb.equal(root.get("author").get("id"), userId);
                case OTHERS -> cb.notEqual(root.get("author").get("id"), userId);
            };
        };
    }

    public static Specification<EssayBaseText> filter(
            String search,
            Integer privacy,
            EssayCategory category,
            Language language,
            EssayRecommendedLevel recommendedLevel
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.isNull(root.get("deletedAt")));

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase()) + "%";
                predicates.add(cb.like(cb.lower(root.get("title")), pattern, '\\'));
            }

            if (privacy != null) {
                predicates.add(cb.equal(root.get("privacy"), privacy));
            }

            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }

            if (language != null) {
                predicates.add(cb.equal(root.get("language"), language));
            }

            if (recommendedLevel != null) {
                predicates.add(cb.equal(root.get("recommendedLevel"), recommendedLevel));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
