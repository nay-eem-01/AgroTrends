package com.project.agriculturalblogapplication.identity.api;

import java.util.Optional;
import java.util.Set;

public interface MemberAuthentication {

    Optional<Member> authenticateAccessToken(String token);

    record Member(long accountId, long sessionId, Set<String> roles) {

        public Member {
            roles = Set.copyOf(roles);
        }
    }
}
