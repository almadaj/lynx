package com.schoolar.lynx.domain.model;

import com.schoolar.lynx.domain.enums.EventType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "notification", schema = "evento")
@Builder
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(length = 150)
    private String title;

    // Nula quando o aviso não é de uma instituição (ex.: correção da redação de aluno sem vínculo).
    @ManyToOne
    @JoinColumn(name = "company_id")
    private Company company;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventType type;

    @Column(length = 300)
    private String message;

    // Id do que gerou a notificação (ex.: a tentativa de redação), para o front abrir o item.
    @Column(name = "reference_id")
    private UUID referenceId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
