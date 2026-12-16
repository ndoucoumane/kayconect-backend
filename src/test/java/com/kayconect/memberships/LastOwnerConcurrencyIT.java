package com.kayconect.memberships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.identity.UserSummary;
import com.kayconect.memberships.infrastructure.MembershipRepository;
import com.kayconect.support.ApiIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;

/**
 * Deux propriétaires qui se rétrogradent mutuellement au même instant : le verrou pessimiste
 * garantit qu'un seul réussit et que l'organisation conserve un propriétaire.
 */
class LastOwnerConcurrencyIT extends ApiIntegrationTest {

    @Autowired
    private MembershipRepository membershipRepository;

    @RepeatedTest(3)
    void concurrentDemotionsKeepAtLeastOneOwner() throws Exception {
        UserSummary first = createActiveUser();
        UUID organizationId = createOrganization(first);
        UserSummary second = createActiveUser();
        UUID secondMembershipId = addMember(first, organizationId, second, OrganizationRole.ORGANIZATION_OWNER);
        UUID firstMembershipId = membershipRepository
                .findByOrganizationIdAndUserIdAndStatus(organizationId, first.id(), MembershipStatus.ACTIVE)
                .orElseThrow().getId();

        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Integer>> demotions = List.of(
                demote(start, first, organizationId, secondMembershipId),
                demote(start, second, organizationId, firstMembershipId));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> futures = demotions.stream().map(executor::submit).toList();
            start.countDown();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(membershipRepository.findByOrganizationIdAndStatusAndRole(organizationId, MembershipStatus.ACTIVE,
                OrganizationRole.ORGANIZATION_OWNER, Pageable.unpaged()).getTotalElements()).isEqualTo(1);
    }

    private Callable<Integer> demote(CountDownLatch start, UserSummary actor, UUID organizationId, UUID membershipId) {
        return () -> {
            start.await();
            return mockMvc.perform(patch("/api/v1/organizations/{id}/members/{m}", organizationId, membershipId)
                            .with(as(actor))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("role", "ORGANIZATION_ADMIN"))))
                    .andReturn().getResponse().getStatus();
        };
    }
}
