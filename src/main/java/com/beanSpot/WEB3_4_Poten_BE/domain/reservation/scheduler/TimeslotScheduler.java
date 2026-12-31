package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
// Scheduled by TimeSlotJobScheduler
@RequiredArgsConstructor
public class TimeslotScheduler {

    private final JobLauncher jobLauncher;
    private final Job createTimeSlotJob; // Job 설정 파일(CreateTimeSlotJobConfig)에 정의된 Job Bean

    // 매일 새벽 1시에 실행
    @Scheduled(cron = "0 0 1 * * ?")
    public void runCreateTimeSlotJob() {
        try {
            // Spring Batch는 동일한 Job Parameter로 Job을 두 번 실행할 수 없으므로,
            // 매번 다른 Job Parameter를 생성해 주어야 합니다.
            // 가장 간단한 방법은 현재 시간을 파라미터로 넘기는 것입니다.
            JobParameters jobParameters = new JobParametersBuilder()
                    .addString("run.date", LocalDate.now().toString())
                    .toJobParameters();

            log.info(">>>>>> Start CreateTimeSlotJob at {}", LocalDateTime.now());
            jobLauncher.run(createTimeSlotJob, jobParameters);
            log.info(">>>>>> CreateTimeSlotJob Completed Successfully at {}", LocalDateTime.now());

        } catch (Exception e) {
            log.error("!!!!!! CreateTimeSlotJob failed", e);
        }
    }
}