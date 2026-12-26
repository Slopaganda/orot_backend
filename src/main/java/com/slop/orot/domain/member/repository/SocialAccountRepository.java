package com.slop.orot.domain.member.repository;

import com.slop.orot.domain.member.entity.SocialAccount;
import com.slop.orot.domain.member.entity.SocialProvider;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    @EntityGraph(attributePaths = "member")
    Optional<SocialAccount> findByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    List<SocialAccount> findByMember_MemberIdOrderBySocialAccountId(Long memberId);
}
