package com.beanSpot.WEB3_4_Poten_BE.global.batch.job;

import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Component
public class TimeSlotItemProcessor implements ItemProcessor<Cafe, List<TimeSlot>> {

    private static final int DAYS_FROM_TODAY = 30;
    private static final int OPEN_HOUR = 9;
    private static final int CLOSE_HOUR = 21;

    @Override
    public List<TimeSlot> process(Cafe cafe) throws Exception {
        List<TimeSlot> timeSlots = new ArrayList<>();
        LocalDate today = LocalDate.now();

        LocalDate targetDate = today.plusDays(DAYS_FROM_TODAY);
        for (int hour = OPEN_HOUR; hour < CLOSE_HOUR; hour++) {
            TimeSlot timeSlot = TimeSlot.builder()
                    .cafe(cafe)
                    .date(targetDate)
                    .startTime(LocalTime.of(hour, 0))
                    .minSeatCapacity(1)
                    .maxSeatCapacity(cafe.getCapacity())
                    .maxQuantity(1)
                    .build();
            timeSlots.add(timeSlot);
        }

        return timeSlots;
    }
}
