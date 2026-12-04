package com.cgv.catalogservice.service.impl;

import com.cgv.catalogservice.dto.response.CinemaResponse;
import com.cgv.catalogservice.entity.Cinema;
import com.cgv.catalogservice.entity.CinemaAmenity;
import com.cgv.catalogservice.entity.CinemaAmenityId;
import com.cgv.catalogservice.enums.Amenity;
import com.cgv.catalogservice.enums.CinemaStatus;
import com.cgv.catalogservice.mapper.CinemaMapper;
import com.cgv.catalogservice.repository.CinemaAmenityRepository;
import com.cgv.catalogservice.repository.CinemaRepository;
import com.cgv.catalogservice.repository.RegionRepository;
import com.cgv.catalogservice.repository.RoomRepository;
import com.cgv.catalogservice.repository.SeatRepository;
import com.cgv.catalogservice.repository.ShowtimeRepository;
import com.cgv.catalogservice.service.CatalogRealtimeService;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CinemaAmenitiesResponseTest {

    @Test
    void cinemaResponseContainsAmenitiesAndSurvivesRedisCache() {
        UUID cinemaId = UUID.randomUUID();
        Cinema cinema = Cinema.builder().id(cinemaId).name("CGV Vincom Đồng Khởi").build();

        CinemaRepository cinemaRepository = mock(CinemaRepository.class);
        CinemaMapper cinemaMapper = mock(CinemaMapper.class);
        CinemaAmenityRepository amenityRepository = mock(CinemaAmenityRepository.class);
        when(cinemaRepository.findById(cinemaId)).thenReturn(Optional.of(cinema));
        when(cinemaMapper.toResponse(cinema)).thenReturn(new CinemaResponse(cinemaId, 1, "Hồ Chí Minh",
                cinema.getName(), null, null, null, null, null, CinemaStatus.ACTIVE, null, null, null));
        when(amenityRepository.findByIdCinemaIdIn(any())).thenReturn(List.of(
                amenity(cinema, Amenity.SWEETBOX), amenity(cinema, Amenity.IMAX)));

        CinemaServiceImpl service = new CinemaServiceImpl(cinemaRepository, mock(RegionRepository.class),
                mock(RoomRepository.class), mock(SeatRepository.class), mock(ShowtimeRepository.class),
                cinemaMapper, amenityRepository, mock(CatalogRealtimeService.class));

        CinemaResponse response = service.getCinemaById(cinemaId);
        assertEquals(List.of(Amenity.IMAX, Amenity.SWEETBOX), response.amenities());

        // getCinemaById được @Cacheable với RedisSerializer.json: phải đọc lại được danh sách tiện ích
        RedisSerializer<Object> serializer = RedisSerializer.json();
        Object cached = serializer.deserialize(serializer.serialize(response));
        assertEquals(response, cached);
    }

    private static CinemaAmenity amenity(Cinema cinema, Amenity amenity) {
        return CinemaAmenity.builder().id(new CinemaAmenityId(cinema.getId(), amenity)).cinema(cinema).build();
    }
}
