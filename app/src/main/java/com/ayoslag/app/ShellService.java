package com.ayoslag.app;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Runs inside the process that Shizuku starts, so it has root or adb shell rights. */
public class ShellService extends IShellService.Stub {

    private static final int LIMIT = 200_000;

    public ShellService() { }

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public String run(String script) {
        try {
            Process process = new ProcessBuilder("sh", "-c", script)
                    .redirectErrorStream(true)
                    .start();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = process.getInputStream()) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    bytes.write(buffer, 0, n);
                }
            }
            process.waitFor();
            String output = bytes.toString("UTF-8");
            // Maliit lang ang kayang ipasa ng Binder, kaya dulo lang ang ibinabalik.
            return output.length() > LIMIT ? output.substring(output.length() - LIMIT) : output;
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }
}
