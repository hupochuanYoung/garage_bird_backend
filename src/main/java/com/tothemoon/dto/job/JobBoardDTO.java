package com.tothemoon.dto.job;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record JobBoardDTO(
  List<JobDTO> booked,
  List<JobDTO> inProgress,
  List<JobDTO> ready,
  List<JobDTO> collected,
  Map<LocalDate, Long> dailyCounts
) {}
