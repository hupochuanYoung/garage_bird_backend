package com.tothemoon.mapper;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.tothemoon.dto.*;
import com.tothemoon.entity.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Pure mapping only: no saves, no external calls. */
@Component
public class GarageMapper {

  private final ObjectMapper snake;

  public GarageMapper(ObjectMapper objectMapper) {
    // notification_settings_json is stored snake_case; the API DTO is camelCase.
    this.snake =
        objectMapper
            .copy()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
  }

  public GarageSummaryDTO toSummary(GarageEntity g) {
    return new GarageSummaryDTO(
        g.getId(), g.getName(), g.getCity(), g.getPhone(), g.getTimezone(), g.getCurrency());
  }

  public GarageDetailDTO toDetail(
      GarageEntity g, List<GarageBusinessHoursEntity> hours, List<GarageClosureEntity> closures) {
    return new GarageDetailDTO(
        g.getId(),
        g.getName(),
        g.getPhone(),
        g.getEmail(),
        g.getAddressLine1(),
        g.getAddressLine2(),
        g.getCity(),
        g.getCounty(),
        g.getEircode(),
        g.getTimezone(),
        g.getCurrency(),
        g.getMaxDailyCapacity(),
        g.getLeadTimeHours(),
        hours.stream().map(this::toHoursDto).toList(),
        closures.stream().map(this::toClosureDto).toList(),
        toSettingsDto(g.getNotificationSettingsJson()));
  }

  public BusinessHoursDTO toHoursDto(GarageBusinessHoursEntity h) {
    return new BusinessHoursDTO(h.getId(), h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime());
  }

  public GarageClosureDTO toClosureDto(GarageClosureEntity c) {
    return new GarageClosureDTO(c.getId(), c.getStartDate(), c.getEndDate(), c.getReason());
  }

  public GarageClosureDTO toPublicClosureDto(GarageClosureEntity c) {
    return new GarageClosureDTO(c.getId(), c.getStartDate(), c.getEndDate(), null);
  }

  /** Empty stored object ({}) maps to a DTO with all nulls, meaning automatic sending is off. */
  public NotificationSettingsDTO toSettingsDto(Map<String, Object> json) {
    return snake.convertValue(json == null ? Map.of() : json, NotificationSettingsDTO.class);
  }

  public Map<String, Object> toSettingsJson(NotificationSettingsDTO dto) {
    if (dto == null) {
      return new HashMap<>();
    }
    return snake.convertValue(dto, new TypeReference<HashMap<String, Object>>() {});
  }
}
