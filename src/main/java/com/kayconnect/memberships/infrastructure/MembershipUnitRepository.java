package com.kayconnect.memberships.infrastructure;

import com.kayconnect.memberships.domain.MembershipUnit;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipUnitRepository extends JpaRepository<MembershipUnit, MembershipUnit.Key> {

    @Query("select mu from MembershipUnit mu where mu.id.membershipId in :membershipIds")
    List<MembershipUnit> findByMembershipIds(@Param("membershipIds") Collection<UUID> membershipIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from MembershipUnit mu where mu.id.membershipId = :membershipId")
    void deleteByMembershipId(@Param("membershipId") UUID membershipId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from MembershipUnit mu where mu.id.unitId = :unitId")
    void deleteByUnitId(@Param("unitId") UUID unitId);
}
