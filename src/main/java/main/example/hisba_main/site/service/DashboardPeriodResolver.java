package main.example.hisba_main.site.service;

import main.example.hisba_main.site.dto.DashboardPeriod;

import java.time.LocalDate;

public interface DashboardPeriodResolver {

    DashboardPeriod resolve(LocalDate from, LocalDate to);
}
