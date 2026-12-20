package com.kayconnect.identity;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.identity.infrastructure.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class UserServiceTests {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserService userService;

    @Test
    void refusesDuplicateEmailWithoutSaving() {
        when(userRepository.existsByEmail("awa@kayconnect.test")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(
                new CreateUserCommand(" AWA@KayConnect.test ", "Awa", "Diop", null, null)))
                .isInstanceOf(ConflictException.class)
                .extracting("code").isEqualTo("EMAIL_ALREADY_USED");
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void unknownUserIsReportedAsNotFound() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.changeStatus(userId, UserStatus.ACTIVE))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting("code").isEqualTo("USER_NOT_FOUND");
    }
}
