package com.beanSpot.WEB3_4_Poten_BE.global.batch.job;

import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockTimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JpaPagingItemReader;
import org.springframework.batch.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.SocketTimeoutException;
import java.util.List;


@Slf4j
@Configuration
@RequiredArgsConstructor
public class CreateTimeSlotJobConfig {

    private final EntityManagerFactory entityManagerFactory;
    private final TimeSlotItemProcessor timeSlotItemProcessor;
    private final TimeSlotItemWriter timeSlotItemWriter;

    private static final int CHUNK_SIZE = 1000;

    @Bean
    public Job createTimeSlotJob(JobRepository jobRepository, Step createTimeSlotStep) {

        return new JobBuilder("createTimeSlotJob", jobRepository)
                .start(createTimeSlotStep)
                .build();
    }

    @Bean
    public Step createTimeSlotStep(JobRepository jobRepository, PlatformTransactionManager transactionManager) {
        // new StepBuilder를 사용하여 직접 생성
        return new StepBuilder("createTimeSlotStep", jobRepository)
                .<Cafe, List<TimeSlot>>chunk(CHUNK_SIZE, transactionManager) // 트랜잭션 매니저를 chunk에 전달
                .reader(cafeItemReader())
                .processor(timeSlotItemProcessor)
                .writer(timeSlotItemWriter)
                .faultTolerant() // 내결함성 기능 활성화
                .retry(OptimisticLockingFailureException.class)
                .retry(LockTimeoutException.class) // JPA 표준 락 타임아웃
                .retry(SocketTimeoutException.class)
                .retryLimit(3) // 최대 재시도 횟수 (최초 1회 + 재시도 3회 = 총 4회 시도)
                .build();
    }

    @Bean
    public JpaPagingItemReader<Cafe> cafeItemReader() {
        return new JpaPagingItemReaderBuilder<Cafe>()
                .name("cafeItemReader")
                .entityManagerFactory(entityManagerFactory)
                .pageSize(CHUNK_SIZE)
                .queryString("SELECT c FROM Cafe c ORDER BY c.id")
                .build();
    }
}