package com.nigma.gymwise.GymWise.infrastructure.adapter;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;

@Repository
public interface IUserMembershipCrudRepository extends JpaRepository<UserMembershipEntity, Integer> {

    @Query("SELECT COUNT(DISTINCT m.userId) FROM UserMembershipEntity m WHERE m.active = true AND (m.expirationDate >= CURRENT_DATE OR m.expirationDate IS NULL)")
    long countActiveMembers();

    @Query(value = "SELECT um.pk_id_mbs, um.fk_id_user, " +
            "COALESCE(up.name_user || ' ' || up.last_name, 'Socio') AS member_name, " +
            "up.email, up.phone_number, up.n_document, " +
            "COALESCE(mt.name_membership, 'Sin plan') AS membership_name, " +
            "um.expiration_date, um.active " +
            "FROM user_membership um " +
            "JOIN user_profile up ON um.fk_id_user = up.pk_id_user " +
            "LEFT JOIN membership_type mt ON um.fk_id_type_membership = mt.pk_id_mbs_type " +
            "ORDER BY um.expiration_date ASC", nativeQuery = true)
    java.util.List<Object[]> findMembershipsDetailed();

    @Query(value = "SELECT * FROM user_membership WHERE fk_id_user = :userId ORDER BY expiration_date DESC NULLS LAST LIMIT 1", nativeQuery = true)
    java.util.Optional<UserMembershipEntity> findByUserId(@org.springframework.data.repository.query.Param("userId") Integer userId);

    java.util.List<UserMembershipEntity> findByTrainerId(Integer trainerId);

    java.util.List<UserMembershipEntity> findByTypeMembershipIdIn(java.util.Collection<Integer> typeIds);
}
