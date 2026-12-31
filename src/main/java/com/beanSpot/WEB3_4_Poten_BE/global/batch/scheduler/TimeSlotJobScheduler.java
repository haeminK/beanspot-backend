package com.beanSpot.WEB3_4_Poten_BE.global.batch.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Slf4j
@org.springframework.scheduling.annotation.EnableScheduling
@Component
@RequiredArgsConstructor
public class TimeSlotJobScheduler {

    private final JobLauncher jobLauncher;
    private final Job createTimeSlotJob;

    /**
     * 매일 새벽 1시에 실행.
     * cron = "초 분 시 일 월 요일"
     */
    @Scheduled(cron = "0 0 1 * * *")
    public void runCreateTimeSlotJob() {
        LocalDate today = LocalDate.now();

        JobParameters jobParameters = new JobParametersBuilder()
                .addString("runDate", today.toString()) // 매번 다른 값 -> 재실행 인식 방지
                .toJobParameters();

        try {
            log.info("[TimeSlotJobScheduler] createTimeSlotJob 시작 - runDate={}", today);
            jobLauncher.run(createTimeSlotJob, jobParameters);
            log.info("[TimeSlotJobScheduler] createTimeSlotJob 정상 종료 - runDate={}", today);
        } catch (Exception e) {
            log.error("[TimeSlotJobScheduler] createTimeSlotJob 실행 중 예외 발생 - runDate={}", today, e);
        }
    }
}
