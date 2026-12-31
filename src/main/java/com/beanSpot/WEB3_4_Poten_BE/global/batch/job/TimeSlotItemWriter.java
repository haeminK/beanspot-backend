package com.beanSpot.WEB3_4_Poten_BE.global.batch.job;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.TimeSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TimeSlotItemWriter implements ItemWriter<List<TimeSlot>> {

    private final TimeSlotRepository timeSlotRepository;

    @Override
    public void write(Chunk<? extends List<TimeSlot>> chunk) throws Exception {
        List<TimeSlot> allTimeSlots = new ArrayList<>();

        for (List<TimeSlot> timeSlots : chunk.getItems()) {
            allTimeSlots.addAll(timeSlots);
        }

        timeSlotRepository.saveAll(allTimeSlots);
    }
}
