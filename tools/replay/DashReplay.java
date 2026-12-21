package com.local.dasherfilter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Decides a report's "Dash step decisions" lines again with this checkout's DashDecision; see replay-report.sh. */
public final class DashReplay {
    public static void main(String[] args) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        int lines = 0;
        int differ = 0;
        for (String line; (line = in.readLine()) != null; ) {
            line = line.trim();
            if (line.startsWith("~") && line.contains(" did ")) System.out.println(line);
            String replayed = DashTrace.replay(line);
            if (replayed == null) continue;
            lines++;
            if (replayed.contains("  NOW ")) differ++;
            System.out.println(replayed);
        }
        System.out.println(lines + " decisions replayed, " + differ + " chosen differently now");
    }
}
