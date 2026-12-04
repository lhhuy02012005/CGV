package com.cgv.catalogservice.service.impl;

import com.cgv.catalogservice.dto.request.cinemaamenity.CinemaAmenityCreateRequest;
import com.cgv.catalogservice.dto.response.CinemaAmenityResponse;
import com.cgv.catalogservice.entity.Cinema;
import com.cgv.catalogservice.entity.CinemaAmenity;
import com.cgv.catalogservice.entity.CinemaAmenityId;
import com.cgv.catalogservice.enums.Amenity;
import com.cgv.catalogservice.exception.ResourceConflictException;
import com.cgv.catalogservice.mapper.CinemaAmenityMapper;
import com.cgv.catalogservice.repository.CinemaAmenityRepository;
import com.cgv.catalogservice.repository.CinemaRepository;
import com.cgv.catalogservice.service.CinemaAmenityService;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j(topic = "CINEMA-AMENITY-SERVICE")
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CinemaAmenityServiceImpl
        implements CinemaAmenityService {

    CinemaAmenityRepository cinemaAmenityRepository;
    CinemaRepository cinemaRepository;

    CinemaAmenityMapper cinemaAmenityMapper;

    @Override
    @Caching(evict = {
            @CacheEvict(value = "cinema", allEntries = true),
            @CacheEvict(value = "cinemasByRegion", allEntries = true),
            @CacheEvict(value = "cinemas", allEntries = true)
    })
    @Transactional
    public CinemaAmenityResponse createCinemaAmenity(
            CinemaAmenityCreateRequest request
    ) {

        log.info("Creating cinema amenity: cinemaId={}, amenity={}", request.cinemaId(), request.amenity());

        if (cinemaAmenityRepository.existsByIdCinemaIdAndIdAmenity(
                request.cinemaId(),
                request.amenity()
        )) {
            throw new ResourceConflictException(
                    "Rạp chiếu đã có tiện ích " + request.amenity()
            );
        }

        Cinema cinema = cinemaRepository
                .findById(request.cinemaId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Không tìm thấy rạp chiếu phim với id: "
                                        + request.cinemaId()
                        )
                );

        CinemaAmenity cinemaAmenity =
                cinemaAmenityMapper.toEntity(request, cinema);

        CinemaAmenity savedCinemaAmenity =
                cinemaAmenityRepository.save(cinemaAmenity);

        return cinemaAmenityMapper.toResponse(
                savedCinemaAmenity
        );
    }

    @Override
    @Caching(evict = {
            @CacheEvict(value = "cinema", allEntries = true),
            @CacheEvict(value = "cinemasByRegion", allEntries = true),
            @CacheEvict(value = "cinemas", allEntries = true)
    })
    @Transactional
    public void deleteCinemaAmenity(
            UUID cinemaId,
            Amenity amenity
    ) {

        log.info("Deleting cinema amenity: cinemaId={}, amenity={}", cinemaId, amenity);

        CinemaAmenityId cinemaAmenityId =
                new CinemaAmenityId(cinemaId, amenity);

        if (!cinemaAmenityRepository.existsById(cinemaAmenityId)) {
            throw new EntityNotFoundException(
                    "Không tìm thấy tiện ích "
                            + amenity
                            + " của rạp "
                            + cinemaId
            );
        }

        cinemaAmenityRepository.deleteById(
                cinemaAmenityId
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CinemaAmenityResponse> getAmenitiesByCinemaId(
            UUID cinemaId
    ) {

        log.debug("Getting amenities by cinema: cinemaId={}", cinemaId);
        if (!cinemaRepository.existsById(cinemaId)) {
            throw new EntityNotFoundException(
                    "Không tìm thấy rạp chiếu phim với id: " + cinemaId
            );
        }

        List<CinemaAmenity> amenities =
                cinemaAmenityRepository.findByIdCinemaId(cinemaId);

        return cinemaAmenityMapper.toResponseList(amenities);
    }
}
