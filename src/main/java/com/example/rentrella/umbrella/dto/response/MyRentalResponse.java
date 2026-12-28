package com.example.rentrella.umbrella.dto.response;

import java.time.LocalDateTime;

public record MyRentalResponse(
        boolean hasRental,
        Long rentalId,
        Long deviceId,
        MyUmbrellaStatus status,
        LocalDateTime rentedAt,
        LocalDateTime dueAt,
        boolean locked,
        LocalDateTime lockAvailableAt,
        String unavailableReason,
        long totalCount,
        long availableCount,
        /* 대여 요청을 받은 기기가 칸을 열었다고 보고하기를 기다리는 중인지. 대여 중이 아니면 false */
        boolean opening,
        /* 대여 중인 칸이 자동으로 닫히기를 기다리는 중인지. 대여 중이 아니면 false */
        boolean closing,
        /* 닫기 명령을 기기에 전달할 수 있게 되는 시각. 닫히는 중이 아니면 null */
        LocalDateTime closesAt
) {}
