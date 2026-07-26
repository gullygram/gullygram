package com.gullygram.backend.service;

import com.gullygram.backend.config.AgeBandProperties;
import com.gullygram.backend.dto.request.FamilyMemberRequest;
import com.gullygram.backend.dto.response.FamilyMemberResponse;
import com.gullygram.backend.entity.FamilyMember;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.FamilyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Per-user "My Family" CRUD. Category is derived from age via config. */
@Service
@RequiredArgsConstructor
public class FamilyService {

    private final FamilyMemberRepository familyMemberRepository;
    private final AgeBandProperties ageBands;

    @Transactional(readOnly = true)
    public List<FamilyMemberResponse> list(UUID userId) {
        return familyMemberRepository.findByUserIdOrderByCreatedAtAsc(userId).stream()
            .map(m -> FamilyMemberResponse.from(m, ageBands.categoryFor(m.getAge())))
            .toList();
    }

    @Transactional
    public FamilyMemberResponse add(UUID userId, FamilyMemberRequest request) {
        FamilyMember member = FamilyMember.builder()
            .userId(userId)
            .name(request.getName().trim())
            .age(request.getAge())
            .build();
        member = familyMemberRepository.save(member);
        return FamilyMemberResponse.from(member, ageBands.categoryFor(member.getAge()));
    }

    @Transactional
    public FamilyMemberResponse update(UUID userId, UUID memberId, FamilyMemberRequest request) {
        FamilyMember member = owned(userId, memberId);
        member.setName(request.getName().trim());
        member.setAge(request.getAge());
        member = familyMemberRepository.save(member);
        return FamilyMemberResponse.from(member, ageBands.categoryFor(member.getAge()));
    }

    @Transactional
    public void delete(UUID userId, UUID memberId) {
        familyMemberRepository.delete(owned(userId, memberId));
    }

    private FamilyMember owned(UUID userId, UUID memberId) {
        FamilyMember member = familyMemberRepository.findById(memberId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        if (!member.getUserId().equals(userId)) {
            throw new BadRequestException("Member does not belong to you");
        }
        return member;
    }
}
