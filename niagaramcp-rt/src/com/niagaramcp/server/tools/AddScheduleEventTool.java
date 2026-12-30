/*
 * Copyright 2026 niagaramcp contributors.
 * Licensed under the Apache License, Version 2.0.
 */
package com.niagaramcp.server.tools;

import javax.baja.naming.SlotPath;
import javax.baja.schedule.BAbstractSchedule;
import javax.baja.schedule.BBooleanSchedule;
import javax.baja.schedule.BCompositeSchedule;
import javax.baja.schedule.BDailySchedule;
import javax.baja.schedule.BDateSchedule;
import javax.baja.schedule.BWeekAndDaySchedule;
import javax.baja.status.BStatusBoolean;
import javax.baja.sys.BMonth;
import javax.baja.sys.BObject;
import javax.baja.sys.BTime;
import javax.baja.sys.Property;
import javax.baja.user.BUser;
import java.time.LocalTime;
import com.niagaramcp.json.JSONObject;
import com.niagaramcp.server.CallContext;
import com.niagaramcp.server.McpProtocol;
import com.niagaramcp.server.auth.UserContextGateway;

/**
 * Adds one complete special event to a {@link BBooleanSchedule}: its day, one time block and the
 * on/off value. {@code createComponent} + {@code setSlot} can't do this, because a time block's
 * value is a status value held in a slot that a blank block doesn't have, and because the blank
 * event matches every day until its date is set. Here the event is built first and added once.
 *
 * <p>Edit an event by removing it with {@code removeComponent} and adding it again.
 */
public final class AddScheduleEventTool implements Tool {

  @Override public String name()                  { return "addScheduleEvent"; }
  @Override public String getCategory()           { return "write"; }
  @Override public boolean requiresUserContext()  { return true; }
  @Override public ToolAnnotations annotations()  { return ToolAnnotations.MUTATION; }

  @Override public String description() {
    return "Add a special event to a BooleanSchedule, under the calling user's Niagara permissions. "
        + "Args: scheduleOrd, name, exactly one of weekday (every week) or date (one day), start, finish, "
        + "value (true = on), optional top. Events higher in the list win; new events go to the bottom "
        + "unless top is true. Fails if the name is taken.";
  }

  @Override public String schemaJson() {
    return ToolSchemaHelpers.objectSchema(
        new String[]{"scheduleOrd", "name", "start", "finish", "value"},
        "scheduleOrd", ToolSchemaHelpers.ordParam("Ord of the BooleanSchedule."),
        "name",        ToolSchemaHelpers.stringParam("Event name; spaces are fine."),
        "weekday",     ToolSchemaHelpers.stringParam("Full English day name, for an event every week."),
        "date",        ToolSchemaHelpers.stringParam("YYYY-MM-DD, for a one-day event."),
        "start",       ToolSchemaHelpers.stringParam("24-hour HH:MM."),
        "finish",      ToolSchemaHelpers.stringParam("24-hour HH:MM; 00:00 = end of day."),
        "value",       ToolSchemaHelpers.boolParam("true = on (occupied), false = off."),
        "top",         ToolSchemaHelpers.boolParam("true = highest priority. Default false."));
  }

  @Override
  public String call(JSONObject args) throws Exception {
    final ScheduleEventArgs a;
    try {
      a = ScheduleEventArgs.parse(args);
    } catch (IllegalArgumentException e) {
      throw invalid(e.getMessage());
    }

    BUser user = CallContext.user();
    if (user == null) {
      throw new McpProtocol.RpcException(McpProtocol.ERR_USER_NOT_FOUND,
          "addScheduleEvent requires a user-Context bearer", new JSONObject());
    }

    BObject obj;
    try {
      obj = Ords.resolve(a.scheduleOrd);
    } catch (Exception e) {
      throw new McpProtocol.RpcException(McpProtocol.ERR_ORD_NOT_RESOLVABLE,
          "scheduleOrd not resolvable: " + e.getMessage(), new JSONObject());
    }
    if (!(obj instanceof BBooleanSchedule)) throw invalid("scheduleOrd is not a BooleanSchedule");

    final BCompositeSchedule events = ((BBooleanSchedule) obj).getSpecialEvents();
    final String slot = SlotPath.escape(a.name);
    if (events.get(slot) != null) throw invalid("An event with this name already exists");

    final BDailySchedule event = new BDailySchedule(days(a), time(a.start), time(a.finish), new BStatusBoolean(a.value));
    UserContextGateway.run(user, UserContextGateway.OpDesc.of(name(), a.scheduleOrd, "add"),
        args, CallContext.sessionId(), cx -> {
          Property p = events.add(slot, event, cx);
          if (a.top) events.reorderToTop(p, cx);
          return null;
        });

    JSONObject result = new JSONObject();
    result.put("ord", Ords.stationOrd(event));
    result.put("days", event.getDays().toString());
    result.put("block", event.getDay().getTimesInOrder()[0].toString());
    return result.toString();
  }

  private static BAbstractSchedule days(ScheduleEventArgs a) {
    if (a.date != null)
      return new BDateSchedule(a.date.getDayOfMonth(), BMonth.make(a.date.getMonthValue() - 1), a.date.getYear());
    BWeekAndDaySchedule w = new BWeekAndDaySchedule();
    w.setWeekday(a.weekday);
    return w;
  }

  private static BTime time(LocalTime t) { return BTime.make(t.getHour(), t.getMinute(), 0); }

  private static McpProtocol.RpcException invalid(String message) {
    return new McpProtocol.RpcException(McpProtocol.ERR_INVALID_PARAMS, message, new JSONObject());
  }
}
