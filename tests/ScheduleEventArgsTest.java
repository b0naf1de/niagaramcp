package com.niagaramcp.server.tools;
import com.niagaramcp.json.JSONObject;
public class ScheduleEventArgsTest {
  static ScheduleEventArgs p(String json) { return ScheduleEventArgs.parse(new JSONObject(json)); }
  static void bad(String json, String why) {
    try { p(json); } catch (IllegalArgumentException e) { assert e.getMessage().contains(why) : e.getMessage(); return; }
    throw new AssertionError("accepted: " + json);
  }
  public static void main(String[] a) {
    String base = "\"scheduleOrd\":\"station:|slot:/S\",\"name\":\"Celebrate Recovery\",\"value\":true,";
    ScheduleEventArgs e = p("{" + base + "\"weekday\":\"Wednesday\",\"start\":\"17:00\",\"finish\":\"21:00\",\"top\":true}");
    assert e.weekday == 3 && e.date == null && e.start.getHour() == 17 && e.finish.getHour() == 21 && e.value && e.top;
    e = p("{" + base.replace("true", "false") + "\"date\":\"2026-12-25\",\"start\":\"00:00\",\"finish\":\"00:00\"}"); // all day off
    assert e.weekday == -1 && e.date.getDayOfMonth() == 25 && !e.value && !e.top;
    assert p("{" + base + "\"weekday\":\"sunday\",\"start\":\"07:00\",\"finish\":\"00:00\"}").weekday == 0; // to midnight
    bad("{" + base + "\"start\":\"17:00\",\"finish\":\"21:00\"}", "exactly one");       // never "every day" by accident
    bad("{" + base + "\"weekday\":\"monday\",\"date\":\"2026-12-25\",\"start\":\"17:00\",\"finish\":\"21:00\"}", "exactly one");
    bad("{" + base + "\"weekday\":\"wensday\",\"start\":\"17:00\",\"finish\":\"21:00\"}", "weekday");
    bad("{" + base + "\"date\":\"2026-02-30\",\"start\":\"17:00\",\"finish\":\"21:00\"}", "date");
    bad("{" + base + "\"weekday\":\"monday\",\"start\":\"21:00\",\"finish\":\"17:00\"}", "after start");
    bad("{" + base + "\"weekday\":\"monday\",\"start\":\"17:00\",\"finish\":\"17:00\"}", "after start");
    bad("{" + base + "\"weekday\":\"monday\",\"start\":\"5pm\",\"finish\":\"21:00\"}", "start");
    bad("{" + base.replace("true", "\"on\"") + "\"weekday\":\"monday\",\"start\":\"17:00\",\"finish\":\"21:00\"}", "value");
    bad("{" + base.replace("\"value\":true,", "") + "\"weekday\":\"monday\",\"start\":\"17:00\",\"finish\":\"21:00\"}", "value");
    bad("{" + base.replace("Celebrate Recovery", " ") + "\"weekday\":\"monday\",\"start\":\"17:00\",\"finish\":\"21:00\"}", "name");
    System.out.println("ScheduleEventArgsTest OK");
  }
}
