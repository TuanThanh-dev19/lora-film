package com.lorafilm.booking.integration.showtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lorafilm.booking.common.exception.BusinessException;
import com.lorafilm.booking.common.exception.IntegrationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Component
public class MovieServiceShowtimeClient implements ShowtimeQueryPort {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public MovieServiceShowtimeClient(RestClient.Builder restClientBuilder,
                                      ObjectMapper objectMapper,
                                      @Value("${booking.integrations.movie-service.base-url:http://localhost:8082}") String baseUrl,
                                      @Value("${app.internal-token}") String internalToken) {
        this.restClient = restClientBuilder
                .baseUrl(baseUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
        this.objectMapper = objectMapper;
    }

    @Override
    public ShowtimeBookingContext getBookingContext(Long showtimeId, List<Long> seatIds) {
        try {
            MovieApiResponse response = restClient.post()
                    .uri("/internal/showtimes/{showtimeId}/booking-context", showtimeId)
                    .body(new BookingContextRequest(seatIds))
                    .retrieve()
                    .body(MovieApiResponse.class);
            if (response == null || response.data == null) {
                throw new IntegrationException("Movie Service returned an empty booking context");
            }
            return response.data.toDomain();
        } catch (RestClientResponseException exception) {
            throw mapUpstreamError(exception);
        } catch (BusinessException | IntegrationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IntegrationException("Showtime information is temporarily unavailable", exception);
        }
    }

    private RuntimeException mapUpstreamError(RestClientResponseException exception) {
        if (exception.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
            return new BusinessException("INVALID_SHOWTIME", "Showtime does not exist", HttpStatus.BAD_REQUEST);
        }
        if (exception.getStatusCode().is4xxClientError()) {
            String upstreamCode = readErrorCode(exception.getResponseBodyAsString());
            if ("INVALID_SHOWTIME_STATUS_TRANSITION".equals(upstreamCode)) {
                return new BusinessException(
                        "SHOWTIME_NOT_OPEN_FOR_SALE", "Showtime is not open for sale", HttpStatus.CONFLICT);
            }
            return new BusinessException(
                    "INVALID_SHOWTIME", "Showtime or selected seats are invalid", HttpStatus.BAD_REQUEST);
        }
        return new IntegrationException("Showtime information is temporarily unavailable", exception);
    }

    private String readErrorCode(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return root.path("errorCode").asText(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private record BookingContextRequest(List<Long> seatIds) {
    }

    private static final class MovieApiResponse {
        public BookingContextData data;
    }

    private static final class BookingContextData {
        public Long movieId;
        public Long cinemaId;
        public Long auditoriumId;
        public ShowtimeData showtime;
        public List<SeatData> selectedSeats;
        public PricingData pricing;
        public OffsetDateTime bookingExpiredAt;

        ShowtimeBookingContext toDomain() {
            if (showtime == null || pricing == null || selectedSeats == null || bookingExpiredAt == null) {
                throw new IntegrationException("Movie Service returned an incomplete booking context");
            }
            return new ShowtimeBookingContext(
                    showtime.id,
                    movieId,
                    cinemaId,
                    auditoriumId,
                    showtime.status,
                    toInstant(showtime.startAt),
                    toInstant(showtime.endAt),
                    selectedSeats.stream().map(seat -> seat.seatId).toList(),
                    pricing.seatAmount,
                    valueOrZero(pricing.discountAmount),
                    valueOrZero(pricing.serviceFee),
                    pricing.totalAmount,
                    pricing.currency,
                    bookingExpiredAt.toInstant());
        }

        private static java.time.Instant toInstant(OffsetDateTime value) {
            return value == null ? null : value.toInstant();
        }

        private static BigDecimal valueOrZero(BigDecimal value) {
            return value == null ? BigDecimal.ZERO : value;
        }
    }

    private static final class ShowtimeData {
        public Long id;
        public String status;
        public OffsetDateTime startAt;
        public OffsetDateTime endAt;
    }

    private static final class SeatData {
        public Long seatId;
    }

    private static final class PricingData {
        public BigDecimal seatAmount;
        public BigDecimal discountAmount;
        public BigDecimal serviceFee;
        public BigDecimal totalAmount;
        public String currency;
    }
}
