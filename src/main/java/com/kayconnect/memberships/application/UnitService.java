package com.kayconnect.memberships.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.memberships.MembershipStatus;
import com.kayconnect.memberships.domain.Membership;
import com.kayconnect.memberships.domain.MembershipUnit;
import com.kayconnect.memberships.domain.OrganizationUnit;
import com.kayconnect.memberships.domain.UnitType;
import com.kayconnect.memberships.infrastructure.MembershipRepository;
import com.kayconnect.memberships.infrastructure.MembershipUnitRepository;
import com.kayconnect.memberships.infrastructure.OrganizationUnitRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Départements et équipes. Lecture : {@link Permission#MEMBER_READ} ; gestion :
 * {@link Permission#TEAM_MANAGE}. Une équipe peut être rattachée à un département de la même
 * organisation ; un collaborateur appartient à un département au plus.
 */
@Service
@Transactional(readOnly = true)
public class UnitService {

    private final OrganizationUnitRepository unitRepository;
    private final MembershipUnitRepository membershipUnitRepository;
    private final MembershipRepository membershipRepository;
    private final AuthorizationService authorizationService;

    UnitService(OrganizationUnitRepository unitRepository, MembershipUnitRepository membershipUnitRepository,
            MembershipRepository membershipRepository, AuthorizationService authorizationService) {
        this.unitRepository = unitRepository;
        this.membershipUnitRepository = membershipUnitRepository;
        this.membershipRepository = membershipRepository;
        this.authorizationService = authorizationService;
    }

    public List<UnitView> list(UUID organizationId) {
        authorizationService.requirePermission(organizationId, Permission.MEMBER_READ);
        return unitRepository.findByOrganizationIdOrderByTypeAscNameAsc(organizationId).stream()
                .map(UnitService::toView).toList();
    }

    @Transactional
    public UnitView create(UUID organizationId, UnitType type, String name, String description, UUID parentId) {
        authorizationService.requirePermission(organizationId, Permission.TEAM_MANAGE);
        validateParent(organizationId, type, parentId);
        requireUniqueName(organizationId, type, name, null);
        return toView(unitRepository.saveAndFlush(new OrganizationUnit(organizationId, type, name, description, parentId)));
    }

    @Transactional
    public UnitView update(UUID organizationId, UUID unitId, String name, String description, UUID parentId) {
        authorizationService.requirePermission(organizationId, Permission.TEAM_MANAGE);
        OrganizationUnit unit = findUnit(organizationId, unitId);
        validateParent(organizationId, unit.getType(), parentId);
        requireUniqueName(organizationId, unit.getType(), name, unit.getId());
        unit.update(name, description, parentId);
        return toView(unitRepository.saveAndFlush(unit));
    }

    /** Suppression explicite ; un département qui contient encore des équipes ne peut pas être supprimé. */
    @Transactional
    public void delete(UUID organizationId, UUID unitId) {
        authorizationService.requirePermission(organizationId, Permission.TEAM_MANAGE);
        OrganizationUnit unit = findUnit(organizationId, unitId);
        if (unitRepository.existsByParentId(unit.getId())) {
            throw new ConflictException("UNIT_NOT_EMPTY", "Ce département contient encore des équipes.");
        }
        membershipUnitRepository.deleteByUnitId(unit.getId());
        unitRepository.deleteById(unit.getId());
    }

    /** Remplace le département et les équipes d'un collaborateur. */
    @Transactional
    public List<UnitView> assign(UUID organizationId, UUID membershipId, UUID departmentId, Collection<UUID> teamIds) {
        authorizationService.requirePermission(organizationId, Permission.TEAM_MANAGE);
        Membership membership = membershipRepository
                .findByIdAndOrganizationIdAndStatus(membershipId, organizationId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("MEMBERSHIP_NOT_FOUND", "Membre introuvable."));

        Set<UUID> requested = new HashSet<>(teamIds);
        if (departmentId != null) {
            requested.add(departmentId);
        }
        Map<UUID, OrganizationUnit> units = unitRepository.findByOrganizationIdAndIdIn(organizationId, requested).stream()
                .collect(Collectors.toMap(OrganizationUnit::getId, Function.identity()));
        if (units.size() != requested.size()) {
            throw new ResourceNotFoundException("UNIT_NOT_FOUND", "Département ou équipe introuvable.");
        }
        if (departmentId != null && units.get(departmentId).getType() != UnitType.DEPARTMENT) {
            throw new BusinessRuleException("UNIT_TYPE_MISMATCH", "departmentId doit désigner un département.");
        }
        if (teamIds.stream().anyMatch(id -> units.get(id).getType() != UnitType.TEAM)) {
            throw new BusinessRuleException("UNIT_TYPE_MISMATCH", "teamIds ne doit contenir que des équipes.");
        }

        membershipUnitRepository.deleteByMembershipId(membership.getId());
        List<MembershipUnit> assignments = new ArrayList<>();
        units.values().forEach(unit -> assignments.add(new MembershipUnit(membership.getId(), unit)));
        membershipUnitRepository.saveAllAndFlush(assignments);
        return units.values().stream().map(UnitService::toView).toList();
    }

    /** Unités de plusieurs collaborateurs, en deux requêtes. */
    Map<UUID, List<UnitView>> unitsOf(Collection<UUID> membershipIds) {
        if (membershipIds.isEmpty()) {
            return Map.of();
        }
        List<MembershipUnit> assignments = membershipUnitRepository.findByMembershipIds(membershipIds);
        Map<UUID, OrganizationUnit> units = unitRepository.findAllById(
                        assignments.stream().map(MembershipUnit::getUnitId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(OrganizationUnit::getId, Function.identity()));
        return assignments.stream().collect(Collectors.groupingBy(MembershipUnit::getMembershipId,
                Collectors.mapping(assignment -> toView(units.get(assignment.getUnitId())), Collectors.toList())));
    }

    private void validateParent(UUID organizationId, UnitType type, UUID parentId) {
        if (parentId == null) {
            return;
        }
        if (type == UnitType.DEPARTMENT) {
            throw new BusinessRuleException("UNIT_PARENT_NOT_ALLOWED", "Un département ne peut pas avoir de parent.");
        }
        OrganizationUnit parent = unitRepository.findByIdAndOrganizationId(parentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("UNIT_NOT_FOUND", "Département introuvable."));
        if (parent.getType() != UnitType.DEPARTMENT) {
            throw new BusinessRuleException("UNIT_TYPE_MISMATCH", "Une équipe ne peut être rattachée qu'à un département.");
        }
    }

    private void requireUniqueName(UUID organizationId, UnitType type, String name, UUID excludedId) {
        if (unitRepository.nameTaken(organizationId, type, name.strip(), excludedId)) {
            throw new ConflictException("UNIT_NAME_ALREADY_USED", "Ce nom est déjà utilisé.");
        }
    }

    private OrganizationUnit findUnit(UUID organizationId, UUID unitId) {
        return unitRepository.findByIdAndOrganizationId(unitId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("UNIT_NOT_FOUND", "Département ou équipe introuvable."));
    }

    private static UnitView toView(OrganizationUnit unit) {
        return new UnitView(unit.getId(), unit.getType(), unit.getName(), unit.getDescription(), unit.getParentId());
    }
}
