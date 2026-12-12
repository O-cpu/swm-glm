package com.muster.mieterstrom.metering.domain;

import java.time.LocalDate;

public record YearVacations(VacationWindow spring, VacationWindow autumn) {

    public boolean isVacation(LocalDate date) {
        return spring.contains(date) || autumn.contains(date);
    }
}
