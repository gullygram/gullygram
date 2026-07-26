package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.SocietyRequest;
import com.gullygram.backend.dto.response.SocietyResponse;
import com.gullygram.backend.entity.Society;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.SocietyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

/** Admin CRUD for societies. Deletes are soft so future references never break. */
@Service
@RequiredArgsConstructor
public class SocietyAdminService {

    private final SocietyRepository societyRepository;

    @Transactional(readOnly = true)
    public Page<SocietyResponse> list(String search, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Society> societies = StringUtils.hasText(search)
            ? societyRepository.findByDeletedFalseAndNameContainingIgnoreCase(search.trim(), pageable)
            : societyRepository.findByDeletedFalse(pageable);
        return societies.map(SocietyResponse::from);
    }

    @Transactional(readOnly = true)
    public SocietyResponse get(UUID id) {
        return SocietyResponse.from(find(id));
    }

    @Transactional
    public SocietyResponse create(UUID adminId, SocietyRequest request) {
        if (societyRepository.existsByNameIgnoreCaseAndDeletedFalse(request.getName().trim())) {
            throw new BadRequestException("A society with this name already exists");
        }
        Society society = Society.builder()
            .name(request.getName().trim())
            .fullAddress(request.getFullAddress().trim())
            .bannerUrl(request.getBannerUrl())
            .createdBy(adminId)
            .build();
        return SocietyResponse.from(societyRepository.save(society));
    }

    @Transactional
    public SocietyResponse update(UUID id, SocietyRequest request) {
        Society society = find(id);
        String newName = request.getName().trim();
        if (!society.getName().equalsIgnoreCase(newName)
                && societyRepository.existsByNameIgnoreCaseAndDeletedFalse(newName)) {
            throw new BadRequestException("A society with this name already exists");
        }
        society.setName(newName);
        society.setFullAddress(request.getFullAddress().trim());
        society.setBannerUrl(request.getBannerUrl());
        return SocietyResponse.from(societyRepository.save(society));
    }

    @Transactional
    public void delete(UUID id) {
        Society society = find(id);
        society.setDeleted(true);
        societyRepository.save(society);
    }

    public long countActive() {
        return societyRepository.countByDeletedFalse();
    }

    private Society find(UUID id) {
        return societyRepository.findByIdAndDeletedFalse(id)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));
    }
}
