package com.lorafilm.booking.integration.showtime;

import java.util.List;

public interface ShowtimeQueryPort {

    ShowtimeBookingContext getBookingContext(Long showtimeId, List<Long> seatIds);
}
