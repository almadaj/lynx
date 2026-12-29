package com.schoolar.lynx.specification;

import com.schoolar.lynx.domain.enums.EssayAiStatus;
import com.schoolar.lynx.domain.enums.EssayReviewStatus;
import com.schoolar.lynx.domain.model.CourseClassStudent;
import com.schoolar.lynx.domain.model.EssayCorrection;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EssayCorrectionSpecification {

    private EssayCorrectionSpecification() {
    }

    /**
     * Correções que o usuário pode revisar: todas das instituições em que ele é HEADTEACHER+,
     * e, onde ele é TEACHER, só as de alunos das turmas ativas dele. Nunca as próprias.
     */
    public static Specification<EssayCorrection> reviewableBy(
            UUID reviewerId,
            List<UUID> wholeCompanyIds,
            List<UUID> teacherCompanyIds,
            LocalDateTime now
    ) {
        return (root, query, cb) -> {
            Path<UUID> companyId = root.get("company").get("id");
            List<Predicate> scopes = new ArrayList<>();

            if (!wholeCompanyIds.isEmpty()) {
                scopes.add(companyId.in(wholeCompanyIds));
            }

            if (!teacherCompanyIds.isEmpty()) {
                Subquery<Integer> ownClass = query.subquery(Integer.class);
                Root<CourseClassStudent> enrollment = ownClass.from(CourseClassStudent.class);
                Join<Object, Object> courseClass = enrollment.join("courseClass");
                ownClass.select(cb.literal(1)).where(
                        cb.equal(enrollment.get("student"), root.get("student")),
                        cb.equal(courseClass.get("teacher").get("id"), reviewerId),
                        cb.equal(courseClass.get("company").get("id"), companyId),
                        cb.or(
                                cb.isNull(courseClass.get("endDate")),
                                cb.greaterThanOrEqualTo(courseClass.get("endDate"), now)
                        )
                );
                scopes.add(cb.and(companyId.in(teacherCompanyIds), cb.exists(ownClass)));
            }

            Predicate scope = scopes.isEmpty() ? cb.disjunction() : cb.or(scopes.toArray(new Predicate[0]));
            return cb.and(scope, cb.notEqual(root.get("student").get("id"), reviewerId));
        };
    }

    /**
     * Fora da fila: tentativas com a IA em andamento ou que falharam, enquanto o aluno não
     * pediu a correção do professor. Um pedido feito aparece mesmo sem o resultado da IA.
     */
    public static Specification<EssayCorrection> visibleInQueue() {
        return (root, query, cb) -> cb.or(
                cb.equal(root.get("aiStatus"), EssayAiStatus.COMPLETED),
                cb.notEqual(root.get("reviewStatus"), EssayReviewStatus.NOT_REQUESTED)
        );
    }

    public static Specification<EssayCorrection> filter(EssayReviewStatus reviewStatus, String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (reviewStatus != null) {
                predicates.add(cb.equal(root.get("reviewStatus"), reviewStatus));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("baseText").get("title")), pattern, '\\'),
                        cb.like(cb.lower(root.get("student").get("name")), pattern, '\\')
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Pedidos de correção primeiro (o mais antigo no topo), depois as mais recentes.
     * Só ordena a consulta principal; a de contagem não aceita ORDER BY.
     */
    public static Specification<EssayCorrection> queueOrder() {
        return (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                Expression<Integer> requestedFirst = cb.<Integer>selectCase()
                        .when(cb.equal(root.get("reviewStatus"), EssayReviewStatus.REQUESTED), 0)
                        .otherwise(1);
                query.orderBy(
                        cb.asc(requestedFirst),
                        cb.asc(root.get("reviewRequestedAt")),
                        cb.desc(root.get("createdAt"))
                );
            }
            return null;
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
