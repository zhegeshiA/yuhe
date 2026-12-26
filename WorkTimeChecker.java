import java.awt.Font;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;

public class WorkTimeChecker {
    private static final String JSON_FILE = System.getProperty("user.home") + "/worktime.json";
    // 上课期上限
    private static final double NORMAL_WEEK_LIMIT = 28.0;
    // 冬假上限
    private static final double HOLIDAY_WEEK_LIMIT = 40.0;
    private static final double HOLIDAY_DAY_LIMIT = 8.0;

    private static final Map<String, Double> workHours = new HashMap<>();
    private static final SimpleDateFormat fmtYmd = new SimpleDateFormat("yyyy-MM-dd");
    private static final SimpleDateFormat fmtMd = new SimpleDateFormat("MM.dd");

    static {
        fmtYmd.setLenient(false);
        fmtMd.setLenient(false);
    }

    // 判断某一天是否属于冬假：12.19 ~ 次年1.6
    private static boolean isWinterHoliday(Date day) {
        Calendar c = Calendar.getInstance();
        c.setTime(day);
        int m = c.get(Calendar.MONTH);
        int d = c.get(Calendar.DAY_OF_MONTH);
        if (m == Calendar.DECEMBER && d >= 19) return true;
        if (m == Calendar.JANUARY && d <= 6) return true;
        return false;
    }

    // 获取该日期对应的周上限
    private static double getWeekLimitForDay(Date day) {
        return isWinterHoliday(day) ? HOLIDAY_WEEK_LIMIT : NORMAL_WEEK_LIMIT;
    }

    private static String getMaxDateKey() {
        String maxKey = null;
        Date maxDate = null;
        for (String k : workHours.keySet()) {
            try {
                Date d = fmtYmd.parse(k);
                if (maxDate == null || d.after(maxDate)) {
                    maxDate = d;
                    maxKey = k;
                }
            } catch (ParseException ignored) {}
        }
        return maxKey;
    }

    // ========== 改动：参数改成 selectedYear，不再固定 currentYear ==========
    private static Date parseInputDate(String s, int selectedYear) {
        if (s == null || s.isEmpty()) return null;
        if (s.contains(".")) {
            String[] arr = s.split("\\.");
            try {
                int m = Integer.parseInt(arr[0]);
                int d = Integer.parseInt(arr[1]);
                Calendar c = Calendar.getInstance();
                c.set(selectedYear, m - 1, d, 0, 0, 0);
                c.set(Calendar.MILLISECOND, 0);
                return c.getTime();
            } catch (Exception ignored) {
                return null;
            }
        } else {
            try {
                return fmtYmd.parse(s);
            } catch (ParseException ignored) {
                return null;
            }
        }
    }

    public static void main(String[] args) {
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        File jsonFile = new File(JSON_FILE);
        System.out.println("✅ JSON绝对路径：" + jsonFile.getAbsolutePath());
        loadFromJson();

        final int currentYear = Calendar.getInstance().get(Calendar.YEAR);

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("7天滑动工时校验 + 工资结算（16~次月15）");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(950, 750);
            frame.setLayout(null);

            // ========== 新增年份下拉框 ==========
            JLabel labYearSel = new JLabel("选择年份：");
            labYearSel.setBounds(10, 10, 75, 22);
            Integer[] yearOptions = {currentYear, currentYear + 1};
            JComboBox<Integer> cbYear = new JComboBox<>(yearOptions);
            cbYear.setBounds(90, 10, 90, 22);
            cbYear.setSelectedItem(currentYear);

            JLabel labStart = new JLabel("扫描起始：");
            labStart.setBounds(200, 10, 70, 22);
            JTextField tfStart = new JTextField("10.13");
            tfStart.setBounds(280, 10, 80, 22);

            JLabel labEnd = new JLabel("扫描结束：");
            labEnd.setBounds(390, 10, 70, 22);
            JTextField tfEnd = new JTextField();
            tfEnd.setBounds(470, 10, 80, 22);

            JButton btnScan = new JButton("开始扫描校验");
            btnScan.setBounds(570, 8, 130, 26);

            JLabel labRate = new JLabel("时薪：");
            labRate.setBounds(720, 10, 45, 22);
            JTextField tfRate = new JTextField("1300");
            tfRate.setBounds(770, 10, 70, 22);

            JLabel labAddDate = new JLabel("新增记录 日期：");
            labAddDate.setBounds(10, 40, 90, 22);
            JTextField tfAddDate = new JTextField();
            tfAddDate.setBounds(110, 40, 80, 22);

            JLabel labHour = new JLabel("工时：");
            labHour.setBounds(220, 40, 40, 22);
            JTextField tfAddHour = new JTextField();
            tfAddHour.setBounds(270, 40, 60, 22);

            JButton btnAdd = new JButton("添加工时");
            btnAdd.setBounds(360, 38, 100, 26);

            JButton btnCalcSalary = new JButton("按结算周期算工资");
            btnCalcSalary.setBounds(500, 38, 160, 26);

            // 查询往后7天
            JLabel labQuery = new JLabel("查询起始：");
            labQuery.setBounds(10, 70, 70, 22);
            JTextField tfQueryDate = new JTextField();
            tfQueryDate.setBounds(90, 70, 80, 22);
            JButton btnQuery7 = new JButton("查询往后7天");
            btnQuery7.setBounds(200, 68, 130, 26);

            JTextArea textArea = new JTextArea();
            textArea.setFont(new Font("Menlo", Font.PLAIN, 13));
            JScrollPane scrollPane = new JScrollPane(textArea);
            scrollPane.setBounds(10, 100, 915, 610);

            // 初始化默认结束日期
            String maxDateStr = getMaxDateKey();
            if (maxDateStr != null) {
                try {
                    Date maxD = fmtYmd.parse(maxDateStr);
                    tfEnd.setText(fmtMd.format(maxD));
                } catch (ParseException e) {
                    tfEnd.setText(fmtMd.format(Calendar.getInstance().getTime()));
                }
            } else {
                tfEnd.setText(fmtMd.format(Calendar.getInstance().getTime()));
            }

            btnScan.addActionListener(e -> {
                int selYear = (Integer) cbYear.getSelectedItem();
                textArea.setText("");
                String sText = tfStart.getText().trim();
                String eText = tfEnd.getText().trim();
                Date start = parseInputDate(sText, selYear);
                Date end = parseInputDate(eText, selYear);
                if (start == null || end == null) {
                    textArea.append("❌ 日期解析失败！支持格式：10.13 或者 2026-10-13\n");
                    return;
                }
                Calendar cal = Calendar.getInstance();
                cal.setTime(start);
                StringBuilder sb = new StringBuilder();
                sb.append("==== 全部窗口简要 ====\n");
                List<BadItem> badList = new ArrayList<>();
                int totalCount = 0;
                while (!cal.getTime().after(end)) {
                    Date windowStart = cal.getTime();
                    double sum = calc7DaySum(windowStart);
                    boolean holiday = isWinterHoliday(windowStart);
                    double weekLimit = getWeekLimitForDay(windowStart);
                    boolean ok = sum <= weekLimit;
                    String md = fmtMd.format(windowStart);
                    String typeTag = holiday ? "[冬假]" : "[上课]";
                    String tag = ok ? "✅合格" : "❌超标";
                    sb.append(String.format("窗口起始 %s %s | 7天合计：%.2fh 上限：%.2f | %s\n", md, typeTag, sum, weekLimit, tag));
                    if (!ok) {
                        badList.add(new BadItem(windowStart, sum, weekLimit));
                    }
                    totalCount++;
                    cal.add(Calendar.DAY_OF_MONTH, 1);
                }
                sb.append("\n==== 【超标窗口详细明细表】 ====\n");
                if (badList.isEmpty()) {
                    sb.append("✅ 无超标窗口！全部安全\n");
                } else {
                    for (BadItem item : badList) {
                        Date winEnd = addDays(item.startDate, 6);
                        boolean holiday = isWinterHoliday(item.startDate);
                        String typeTag = holiday ? "[冬假]" : "[上课]";
                        sb.append(String.format("\n👉 超标窗口 %s：%s ~ %s，合计：%.2fh（上限%.2f）\n",
                                typeTag, fmtMd.format(item.startDate), fmtMd.format(winEnd), item.sum, item.limit));
                        String[] days = get7DayMd(item.startDate);
                        String[] hours = get7DayHour(item.startDate);
                        sb.append(String.format("%-8s%-8s%-8s%-8s%-8s%-8s%-8s\n", "日期", days[0], days[1], days[2], days[3], days[4], days[5], days[6]));
                        sb.append("----------------------------------------------------------------------\n");
                        sb.append(String.format("%-8s%-8s%-8s%-8s%-8s%-8s%-8s\n", "工时h", hours[0], hours[1], hours[2], hours[3], hours[4], hours[5], hours[6]));
                    }
                }
                sb.append(String.format("\n==== 汇总：一共%d个窗口，超标%d个 ====\n", totalCount, badList.size()));
                textArea.setText(sb.toString());
            });

            btnQuery7.addActionListener(e -> {
                int selYear = (Integer) cbYear.getSelectedItem();
                String qText = tfQueryDate.getText().trim();
                Date queryStart = parseInputDate(qText, selYear);
                if (queryStart == null) {
                    textArea.setText("❌ 查询日期解析失败！支持格式：10.13 或者 2026-10-13");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append("==== 指定起始往后7天明细 ====\n");
                sb.append(String.format("%-12s %-8s %-6s %-10s\n", "日期", "工时", "冬假", "单日检查"));
                sb.append("--------------------------------------------------------\n");
                Calendar cal = Calendar.getInstance();
                cal.setTime(queryStart);
                double total = 0.0;
                for (int i = 0; i < 7; i++) {
                    Date day = cal.getTime();
                    String ymdKey = fmtYmd.format(day);
                    double h = workHours.getOrDefault(ymdKey, 0.0);
                    total += h;
                    boolean holiday = isWinterHoliday(day);
                    String dayCheck = "";
                    if (holiday) {
                        dayCheck = h > HOLIDAY_DAY_LIMIT ? "❌单日超8h" : "✅正常";
                    } else {
                        dayCheck = "无单日限制";
                    }
                    String holidayTag = holiday ? "是" : "否";
                    sb.append(String.format("%-12s %-8.2f %-6s %-10s\n", fmtYmd.format(day), h, holidayTag, dayCheck));
                    cal.add(Calendar.DAY_OF_MONTH, 1);
                }
                double windowLimit = getWeekLimitForDay(queryStart);
                String weekCheck = total > windowLimit ? "❌周合计超标" : "✅周合计正常";
                sb.append("--------------------------------------------------------\n");
                sb.append(String.format("7天合计：%.2f h，窗口上限：%.2f h，%s\n", total, windowLimit, weekCheck));
                textArea.setText(sb.toString());
            });

            btnAdd.addActionListener(e -> {
                int selYear = (Integer) cbYear.getSelectedItem();
                String dStr = tfAddDate.getText().trim();
                String hStr = tfAddHour.getText().trim();
                Date d = parseInputDate(dStr, selYear);
                if (d == null) {
                    textArea.append("\n❌ 添加失败：日期格式错误\n");
                    return;
                }
                double hour;
                try {
                    hour = Double.parseDouble(hStr);
                } catch (NumberFormatException ex) {
                    textArea.append("\n❌ 添加失败：工时必须是数字\n");
                    return;
                }
                String key = fmtYmd.format(d);
                Double oldVal = workHours.get(key);

                boolean dayOverLimit = isWinterHoliday(d) && hour > HOLIDAY_DAY_LIMIT;
                List<BadItem> badAfterCheck = findAllAffectedWindow(d);

                boolean needRollback = false;
                StringBuilder msg = new StringBuilder("⚠️ 添加后有风险：\n");
                boolean hasWarning = false;
                if (dayOverLimit) {
                    hasWarning = true;
                    msg.append(String.format("当日属于冬假，单日 %.2f h 超过上限 %.2f h\n", hour, HOLIDAY_DAY_LIMIT));
                }
                if (!badAfterCheck.isEmpty()) {
                    hasWarning = true;
                    for (BadItem bi : badAfterCheck) {
                        Date winEnd = addDays(bi.startDate, 6);
                        msg.append(String.format("窗口：%s ~ %s，合计 %.2fh（上限%.2f）\n",
                                fmtMd.format(bi.startDate), fmtMd.format(winEnd), bi.sum, bi.limit));
                    }
                }
                if (hasWarning) {
                    msg.append("\n是否仍然保存这条记录？");
                    int opt = JOptionPane.showConfirmDialog(frame, msg.toString(), "工时超标警告", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (opt != JOptionPane.YES_OPTION) {
                        needRollback = true;
                    }
                }
                if (needRollback) {
                    if (oldVal == null) {
                        workHours.remove(key);
                    } else {
                        workHours.put(key, oldVal);
                    }
                    textArea.append("\n🚫 已取消添加\n");
                } else {
                    workHours.put(key, hour);
                    saveToJson();
                    textArea.append(String.format("\n✅ 已保存：%s -> %.2f h\n", key, hour));
                }
                tfAddDate.setText("");
                tfAddHour.setText("");
            });

            btnCalcSalary.addActionListener(e -> {
                double rate;
                try {
                    rate = Double.parseDouble(tfRate.getText().trim());
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(frame, "时薪必须是数字", "错误", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                StringBuilder sb = new StringBuilder("==== 工资结算（周期：每月16日 ~ 次月15日） ====\n");
                Map<String, Double> cycleSum = new HashMap<>();
                for (String dateKey : workHours.keySet()) {
                    try {
                        Date d = fmtYmd.parse(dateKey);
                        String cycleName = getCycleName(d);
                        double h = workHours.get(dateKey);
                        cycleSum.put(cycleName, cycleSum.getOrDefault(cycleName, 0.0) + h);
                    } catch (ParseException ignored) {}
                }
                List<Map.Entry<String, Double>> list = new ArrayList<>(cycleSum.entrySet());
                list.sort(Map.Entry.comparingByKey());
                for (Map.Entry<String, Double> entry : list) {
                    String cycle = entry.getKey();
                    double totalH = entry.getValue();
                    double wage = totalH * rate;
                    sb.append(String.format("周期【%s】｜总工时：%.2f h ｜工资：%.0f\n", cycle, totalH, wage));
                }
                if (list.isEmpty()) {
                    sb.append("暂无工时记录\n");
                }
                textArea.setText(sb.toString());
            });

            frame.add(labYearSel);
            frame.add(cbYear);
            frame.add(labStart);
            frame.add(tfStart);
            frame.add(labEnd);
            frame.add(tfEnd);
            frame.add(btnScan);
            frame.add(labRate);
            frame.add(tfRate);
            frame.add(labAddDate);
            frame.add(tfAddDate);
            frame.add(labHour);
            frame.add(tfAddHour);
            frame.add(btnAdd);
            frame.add(btnCalcSalary);
            frame.add(labQuery);
            frame.add(tfQueryDate);
            frame.add(btnQuery7);
            frame.add(scrollPane);
            frame.setVisible(true);
        });
    }

    private static String getCycleName(Date day) {
        Calendar c = Calendar.getInstance();
        c.setTime(day);
        int m = c.get(Calendar.MONTH);
        int y = c.get(Calendar.YEAR);
        int dayOfMonth = c.get(Calendar.DAY_OF_MONTH);

        Calendar cycleStart = Calendar.getInstance();
        Calendar cycleEnd = Calendar.getInstance();
        if (dayOfMonth >= 16) {
            cycleStart.set(y, m, 16);
            cycleEnd.set(y, m + 1, 15);
        } else {
            cycleStart.set(y, m - 1, 16);
            cycleEnd.set(y, m, 15);
        }
        return fmtYmd.format(cycleStart.getTime()) + " ~ " + fmtYmd.format(cycleEnd.getTime());
    }

    private static List<BadItem> findAllAffectedWindow(Date targetDay) {
        List<BadItem> res = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        cal.setTime(targetDay);
        for (int offset = -6; offset <= 0; offset++) {
            Calendar c = Calendar.getInstance();
            c.setTime(targetDay);
            c.add(Calendar.DAY_OF_MONTH, offset);
            Date winStart = c.getTime();
            double sum = calc7DaySum(winStart);
            double limit = getWeekLimitForDay(winStart);
            if (sum > limit) {
                res.add(new BadItem(winStart, sum, limit));
            }
        }
        return res;
    }

    private static Date addDays(Date date, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.add(Calendar.DAY_OF_MONTH, days);
        return c.getTime();
    }

    private static double calc7DaySum(Date start) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(start);
        double sum = 0;
        for (int i = 0; i < 7; i++) {
            String key = fmtYmd.format(cal.getTime());
            sum += workHours.getOrDefault(key, 0.0);
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return sum;
    }

    private static String[] get7DayMd(Date start) {
        String[] res = new String[7];
        Calendar cal = Calendar.getInstance();
        cal.setTime(start);
        for (int i = 0; i < 7; i++) {
            res[i] = fmtMd.format(cal.getTime());
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return res;
    }

    private static String[] get7DayHour(Date start) {
        String[] res = new String[7];
        Calendar cal = Calendar.getInstance();
        cal.setTime(start);
        for (int i = 0; i < 7; i++) {
            String key = fmtYmd.format(cal.getTime());
            double v = workHours.getOrDefault(key, 0.0);
            res[i] = String.format("%.2f", v);
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return res;
    }

    static class BadItem {
        Date startDate;
        double sum;
        double limit;
        BadItem(Date startDate, double sum, double limit) {
            this.startDate = startDate;
            this.sum = sum;
            this.limit = limit;
        }
    }

    private static void saveToJson() {
        File f = new File(JSON_FILE);
        try (FileWriter fw = new FileWriter(f)) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Double> entry : workHours.entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append("\"").append(entry.getKey()).append("\":").append(entry.getValue());
            }
            sb.append("}");
            fw.write(sb.toString());
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "保存json失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void loadFromJson() {
        File f = new File(JSON_FILE);
        if (!f.exists()) return;
        try (FileReader fr = new FileReader(f)) {
            char[] buf = new char[(int) f.length()];
            fr.read(buf);
            String content = new String(buf).trim();
            if (content.length() < 2) return;
            content = content.substring(1, content.length() - 1);
            String[] pairs = content.split(",");
            for (String p : pairs) {
                p = p.trim();
                if (p.isEmpty()) continue;
                String[] kv = p.split(":");
                if (kv.length != 2) continue;
                String k = kv[0].replace("\"", "").trim();
                double v = Double.parseDouble(kv[1].trim());
                workHours.put(k, v);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "读取json失败，使用空数据：" + e.getMessage(), "警告", JOptionPane.WARNING_MESSAGE);
        }
    }
}
