package com.schoolar.lynx.security;

import com.schoolar.lynx.domain.model.User;
import com.schoolar.lynx.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AuthenticatedUserService {

    private final UserRepository userRepository;

    public User get() {
        return userRepository.findByEmail(currentUserDetails().getUsername())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));
    }

    /**
     * Retorna o id do usuário autenticado sem consultar o banco.
     * Usar em requisições de longa duração (ex.: SSE), onde uma consulta
     * com open-in-view ativo prenderia a conexão até o fim da requisição.
     */
    public UUID getId() {
        return currentUserDetails().getUserId();
    }

    private UserDetailsImpl currentUserDetails() {
        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        return (UserDetailsImpl) authentication.getPrincipal();
    }
}

