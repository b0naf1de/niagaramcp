/*
 * Copyright 2026 niagaramcp contributors.
 * Licensed under the Apache License, Version 2.0.
 */
package com.niagaramcp.server.tools;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;
import com.niagaramcp.json.JSONObject;

/** Checked arguments of {@code addScheduleEvent}. No Niagara types, so it can be tested off-station. */
final class ScheduleEventArgs {
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
  private static final DateTimeFormatter TIME =
      DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);

  final String scheduleOrd, name;
  /** 0 = Sunday, as in {@code BWeekday}; -1 when {@link #date} is given. */
  final int weekday;
  final LocalDate date;
  final LocalTime start, finish;
  final boolean value, top;

  private ScheduleEventArgs(String scheduleOrd, String name, int weekday, LocalDate date,
                            LocalTime start, LocalTime finish, boolean value, boolean top) {
    this.scheduleOrd = scheduleOrd; this.name = name; this.weekday = weekday; this.date = date;
    this.start = start; this.finish = finish; this.value = value; this.top = top;
  }

  /** @throws IllegalArgumentException naming the bad argument */
  static ScheduleEventArgs parse(JSONObject a) {
    String ord = text(a, "scheduleOrd"), name = text(a, "name");
    String day = a.optString("weekday", ""), date = a.optString("date", "");
    // An event with neither would match every day.
    if (day.isEmpty() == date.isEmpty()) throw new IllegalArgumentException("Give exactly one of weekday or date");

    int weekday = -1;
    LocalDate on = null;
    try {
      if (!day.isEmpty()) weekday = DayOfWeek.valueOf(day.toUpperCase(Locale.ROOT)).getValue() % 7;
      else on = LocalDate.parse(date, DATE);
    } catch (DateTimeException e) {
      throw new IllegalArgumentException("date must be a real day as YYYY-MM-DD: " + date);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("weekday must be a full English day name: " + day);
    }

    LocalTime start = time(a, "start"), finish = time(a, "finish");
    // 00:00 as finish means the end of the day, as it does in a Niagara schedule.
    if (!finish.equals(LocalTime.MIDNIGHT) && !finish.isAfter(start))
      throw new IllegalArgumentException("finish must be after start (00:00 = end of day)");

    Object v = a.opt("value");
    if (!(v instanceof Boolean)) throw new IllegalArgumentException("value must be true or false");
    return new ScheduleEventArgs(ord, name, weekday, on, start, finish, (Boolean) v, a.optBoolean("top", false));
  }

  private static String text(JSONObject a, String key) {
    String s = a.optString(key, "").trim();
    if (s.isEmpty()) throw new IllegalArgumentException("Missing required arg: " + key);
    return s;
  }

  private static LocalTime time(JSONObject a, String key) {
    try {
      return LocalTime.parse(a.optString(key, ""), TIME);
    } catch (DateTimeException e) {
      throw new IllegalArgumentException(key + " must be a 24-hour time as HH:MM");
    }
  }
}
