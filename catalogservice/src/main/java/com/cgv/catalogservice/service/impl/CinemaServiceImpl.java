package com.cgv.catalogservice.service.impl;

import com.cgv.catalogservice.dto.request.cinema.CinemaCreateRequest;
import com.cgv.catalogservice.dto.request.cinema.CinemaFilterRequest;
import com.cgv.catalogservice.dto.request.cinema.CinemaUpdateRequest;
import com.cgv.catalogservice.dto.request.cinema.CinemaUpdateStatusRequest;
import com.cgv.catalogservice.dto.response.CinemaResponse;
import com.cgv.catalogservice.dto.response.NearbyCinemaResponse;
import com.cgv.catalogservice.entity.Cinema;
import com.cgv.catalogservice.entity.Region;
import com.cgv.catalogservice.entity.Room;
import com.cgv.catalogservice.entity.Seat;
import com.cgv.catalogservice.enums.CinemaStatus;
import com.cgv.catalogservice.enums.ShowtimeStatus;
import com.cgv.catalogservice.exception.ResourceConflictException;
import com.cgv.catalogservice.mapper.CinemaMapper;
import com.cgv.catalogservice.repository.CinemaRepository;
import com.cgv.catalogservice.repository.RegionRepository;
import com.cgv.catalogservice.repository.RoomRepository;
import com.cgv.catalogservice.repository.SeatRepository;
import com.cgv.catalogservice.repository.ShowtimeRepository;
import com.cgv.catalogservice.service.CinemaService;
import com.cgv.catalogservice.specification.CinemaSpecification;
import com.cgv.catalogservice.util.GeoUtils;
import com.cgv.catalogservice.util.PageResponseUtils;
import com.cgv.commondto.dto.PageResponse;
import jakarta.persistence.EntityNotFoundException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import com.cgv.catalogservice.entity.CinemaAmenity;
import com.cgv.catalogservice.entity.CinemaAmenityId;
import com.cgv.catalogservice.enums.Amenity;
import com.cgv.catalogservice.repository.CinemaAmenityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j(topic = "CINEMA-SERVICE")
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CinemaServiceImpl implements CinemaService {

    CinemaRepository cinemaRepository;
    RegionRepository regionRepository;
    RoomRepository roomRepository;
    SeatRepository seatRepository;
    ShowtimeRepository showtimeRepository;
    CinemaMapper cinemaMapper;
    CinemaAmenityRepository cinemaAmenityRepository;
    com.cgv.catalogservice.service.CatalogRealtimeService catalogRealtimeService;

    @Override
    @CacheEvict(
            value = "cinemasByRegion",
            allEntries = true
    )
    @Transactional
    public CinemaResponse createCinema(CinemaCreateRequest request) {

        log.info("Creating cinema: name={}, regionId={}", request.name(), request.regionId());

        if (cinemaRepository.existsByName(request.name())) {
            throw new ResourceConflictException(
                    "Rạp chiếu với tên '" + request.name() + "' đã tồn tại"
            );
        }

        Region region = regionRepository.findById(request.regionId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Không tìm thấy region với id: " + request.regionId()
                ));

        Cinema cinema = cinemaMapper.toEntity(request);
        cinema.setRegion(region);

        Cinema savedCinema = cinemaRepository.save(cinema);

        return cinemaMapper.toResponse(savedCinema);
    }

    @Override
    @Caching(
            put = {
                    @CachePut(
                            value = "cinema",
                            key = "#cinemaId"
                    )
            },
            evict = {
                    @CacheEvict(
                            value = "cinemasByRegion",
                            allEntries = true
                    )
            }
    )
    @Transactional
    public CinemaResponse updateCinema(UUID cinemaId, CinemaUpdateRequest request) {

        log.info("Updating cinema: cinemaId={}", cinemaId);

        Cinema cinema = cinemaRepository.findById(cinemaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Không tìm thấy cinema với id: " + cinemaId
                ));

        if (request.name() != null
                && cinemaRepository.existsByNameAndIdNot(
                request.name(),
                cinemaId
        )) {

            throw new ResourceConflictException(
                    "Rạp chiếu với tên '"
                            + request.name()
                            + "' đã tồn tại"
            );
        }

        cinemaMapper.updateEntity(request, cinema);

        if (request.regionId() != null) {
            Region region = regionRepository.findById(request.regionId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            "Không tìm thấy region với id: " + request.regionId()
                    ));
            cinema.setRegion(region);
        }

        cinemaRepository.saveAndFlush(cinema);

        return cinemaMapper.toResponse(cinema);
    }

    @Override
    @Caching(
            put = {
                    @CachePut(
                            value = "cinema",
                            key = "#cinemaId"
                    )
            },
            evict = {
                    @CacheEvict(value = "cinemasByRegion", allEntries = true),
                    @CacheEvict(value = "cinemaSchedule", allEntries = true),
                    @CacheEvict(value = "showtime", allEntries = true),
                    @CacheEvict(value = "showtimes", allEntries = true),
                    @CacheEvict(value = "cinemas", allEntries = true)
            }
    )
    @Transactional
    public CinemaResponse updateCinemaStatus(UUID cinemaId, CinemaUpdateStatusRequest request) {

        log.info("Updating cinema status: cinemaId={}, status={}", cinemaId, request.status());

        Cinema cinema = cinemaRepository.findById(cinemaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Không tìm thấy cinema với id: " + cinemaId
                ));

        cinema.setStatus(request.status());

        cinemaRepository.saveAndFlush(cinema);

        try {
            catalogRealtimeService.broadcast("CINEMA_STATUS_CHANGED", java.util.Map.of(
                    "cinemaId", cinemaId.toString(),
                    "status", cinema.getStatus() != null ? cinema.getStatus().name() : "",
                    "name", cinema.getName() != null ? cinema.getName() : ""
            ));
        } catch (Exception e) {
            log.warn("Failed to broadcast CINEMA_STATUS_CHANGED: {}", e.getMessage());
        }

        return cinemaMapper.toResponse(cinema);
    }

    @Override
    @Cacheable(
            value = "cinema",
            key = "#cinemaId"
    )
    @Transactional(readOnly = true)
    public CinemaResponse getCinemaById(UUID cinemaId) {

        log.debug("Getting cinema by id: cinemaId={}", cinemaId);

        Cinema cinema = cinemaRepository.findById(cinemaId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Không tìm thấy cinema với id: " + cinemaId
                ));

        return withAmenities(List.of(cinemaMapper.toResponse(cinema))).get(0);
    }

    @Override
    @Cacheable(
            value = "cinemasByRegion",
            key = "#regionId"
                    + " + ':page=' + #pageable.pageNumber"
                    + " + ':size=' + #pageable.pageSize"
                    + " + ':sort=' + #pageable.sort.toString()"
    )
    @Transactional(readOnly = true)
    public PageResponse<CinemaResponse> getCinemasByRegionId(
            Integer regionId,
            Pageable pageable
    ) {

        log.debug("Getting cinemas by region: regionId={}, page={}, size={}", regionId, pageable.getPageNumber(), pageable.getPageSize());

        if (!regionRepository.existsById(regionId)) {
            throw new EntityNotFoundException(
                    "Không tìm thấy region với id: " + regionId
            );
        }

        Specification<Cinema> spec =
                Specification.allOf(
                        CinemaSpecification.hasRegionId(
                                regionId
                        )
                );

        return PageResponseUtils.findAllAndMap(
                p -> cinemaRepository.findAll(spec, p),
                pageable,
                cinemas -> withAmenities(cinemaMapper.toResponseList(cinemas))
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CinemaResponse> getAllCinemas(
            CinemaFilterRequest filter,
            Pageable pageable
    ) {

        log.debug("Getting all cinemas: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());

        Specification<Cinema> specification =
                Specification.allOf(
                        CinemaSpecification.containsKeyword(
                                filter.keyword()
                        ),
                        CinemaSpecification.hasRegionId(
                                filter.regionId()
                        ),
                        CinemaSpecification.hasRegionSlug(
                                filter.regionSlug()
                        ),
                        CinemaSpecification.hasStatus(
                                filter.status()
                        ),
                        CinemaSpecification.hasAmenity(
                                filter.amenity()
                        )
                );

        return PageResponseUtils.findAllAndMap(
                p -> cinemaRepository.findAll(specification, p),
                pageable,
                cinemas -> withAmenities(cinemaMapper.toResponseList(cinemas))
        );
    }

    /**
     * Gắn danh sách tiện ích (bảng cinema_amenities) vào từng rạp bằng một truy vấn,
     * để FE hiển thị và lọc rạp theo tiện ích.
     * Dùng ArrayList vì kết quả được cache bằng RedisSerializer.json (không đọc lại được List bất biến).
     */
    private List<CinemaResponse> withAmenities(List<CinemaResponse> cinemas) {
        if (cinemas.isEmpty()) {
            return cinemas;
        }
        Map<UUID, List<Amenity>> amenitiesByCinema = cinemaAmenityRepository
                .findByIdCinemaIdIn(cinemas.stream().map(CinemaResponse::id).toList())
                .stream()
                .map(CinemaAmenity::getId)
                .collect(Collectors.groupingBy(
                        CinemaAmenityId::getCinemaId,
                        Collectors.mapping(CinemaAmenityId::getAmenity, Collectors.toList())
                ));
        return cinemas.stream()
                .map(cinema -> cinema.withAmenities(amenitiesByCinema
                        .getOrDefault(cinema.id(), List.of())
                        .stream()
                        .sorted()
                        .collect(Collectors.toCollection(ArrayList::new))))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NearbyCinemaResponse> getNearbyCinemas(double latitude, double longitude, Double radiusKm) {
        List<Cinema> activeCinemas = cinemaRepository.findByStatusWithRegion(CinemaStatus.ACTIVE);

        return activeCinemas.stream()
                .filter(c -> c.getLatitude() != null && c.getLongitude() != null)
                .map(c -> {
                    double dist = GeoUtils.calculateDistanceInKm(latitude, longitude, c.getLatitude(), c.getLongitude());
                    return NearbyCinemaResponse.builder()
                            .id(c.getId())
                            .regionId(c.getRegion() != null ? c.getRegion().getId() : null)
                            .regionName(c.getRegion() != null ? c.getRegion().getName() : null)
                            .name(c.getName())
                            .address(c.getAddress())
                            .phone(c.getPhone())
                            .openingHours(c.getOpeningHours())
                            .latitude(c.getLatitude())
                            .longitude(c.getLongitude())
                            .distanceInKm(dist)
                            .status(c.getStatus())
                            .build();
                })
                .filter(res -> radiusKm == null || res.distanceInKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyCinemaResponse::distanceInKm))
                .toList();
    }

    @Override
    @Caching(
            evict = {
                    @CacheEvict(
                            value = "cinemas",
                            allEntries = true
                    ),
                    @CacheEvict(
                            value = "cinemasByRegion",
                            allEntries = true
                    ),
                    @CacheEvict(
                            value = "roomsByCinema",
                            allEntries = true
                    )
            }
    )
    @Transactional
    public void deleteCinema(UUID cinemaId) {
        log.info("Deleting cinema: cinemaId={}", cinemaId);
        Cinema cinema = cinemaRepository.findById(cinemaId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy rạp chiếu với id: " + cinemaId));

        List<Room> rooms = roomRepository.findByCinemaId(cinemaId);
        for (Room r : rooms) {
            if (showtimeRepository.existsByRoomIdAndStatusAndEndTimeAfter(r.getId(), ShowtimeStatus.SCHEDULED, Instant.now())) {
                throw new ResourceConflictException("Không thể xóa rạp có phòng chiếu đang có lịch chiếu sắp diễn ra.");
            }
            if (showtimeRepository.existsByRoomId(r.getId())) {
                throw new ResourceConflictException("Không thể xóa rạp đã có dữ liệu lịch chiếu. Vui lòng đổi trạng thái rạp sang NGƯNG HOẠT ĐỘNG.");
            }
        }

        for (Room r : rooms) {
            List<Seat> seats = seatRepository.findByRoomId(r.getId());
            if (!seats.isEmpty()) {
                seatRepository.deleteAllInBatch(seats);
            }
            roomRepository.delete(r);
        }

        cinemaRepository.delete(cinema);

        try {
            catalogRealtimeService.broadcast("CINEMA_STATUS_CHANGED", java.util.Map.of(
                    "cinemaId", cinemaId.toString(),
                    "action", "DELETED"
            ));
        } catch (Exception e) {
            log.warn("Failed to broadcast CINEMA_STATUS_CHANGED on delete: {}", e.getMessage());
        }
    }
}
