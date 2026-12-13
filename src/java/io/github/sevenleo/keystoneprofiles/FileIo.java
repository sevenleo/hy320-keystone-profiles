package io.github.sevenleo.keystoneprofiles;

import java.io.RandomAccessFile;

/**
 * Sysfs / file I/O replicating the original {@code com.softwinner.tcorrection.util.Util}
 * semantics exactly (write bytes, read 8 bytes dropping the last byte, parse int),
 * with a {@code su} fallback when the direct attempt fails.
 */
public final class FileIo {
    private FileIo() { }

    public static boolean write(String path, String value) {
        try {
            RandomAccessFile raf = new RandomAccessFile(path, "rw");
            try {
                raf.write(value.getBytes());
            } finally {
                raf.close();
            }
            return true;
        } catch (java.io.IOException e) {
            e.printStackTrace();
            return trySuWrite(path, value);
        }
    }

    public static String read(String path) {
        try {
            RandomAccessFile raf = new RandomAccessFile(path, "r");
            try {
                byte[] buf = new byte[8];
                int n = raf.read(buf);
                if (n <= 0) {
                    return "";
                }
                return new String(buf, 0, n - 1);
            } finally {
                raf.close();
            }
        } catch (java.io.IOException e) {
            e.printStackTrace();
            return trySuRead(path);
        }
    }

    public static int readInt(String path) {
        try {
            RandomAccessFile raf = new RandomAccessFile(path, "r");
            try {
                byte[] buf = new byte[8];
                int n = raf.read(buf);
                if (n <= 0) {
                    return -1;
                }
                return Integer.parseInt(new String(buf, 0, n - 1));
            } finally {
                raf.close();
            }
        } catch (java.io.IOException e) {
            e.printStackTrace();
            String s = trySuRead(path);
            if (s == null || s.isEmpty()) {
                return -1;
            }
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ex) {
                ex.printStackTrace();
                return -1;
            }
        } catch (NumberFormatException e) {
            e.printStackTrace();
            throw e;
        }
    }

    private static boolean trySuWrite(String path, String value) {
        try {
            String cmd = "echo -n '" + esc(value) + "' > '" + esc(path) + "'";
            Process p = new ProcessBuilder("su", "-c", cmd)
                    .redirectErrorStream(true)
                    .start();
            int code = p.waitFor();
            return code == 0;
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }

    private static String trySuRead(String path) {
        try {
            Process p = new ProcessBuilder("su", "-c", "cat '" + esc(path) + "'")
                    .redirectErrorStream(true)
                    .start();
            int code = p.waitFor();
            if (code != 0) {
                return null;
            }
            return readFully(p.getInputStream()).trim();
        } catch (Throwable t) {
            t.printStackTrace();
            return null;
        }
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("'", "'\\''");
    }

    private static String readFully(java.io.InputStream in) throws java.io.IOException {
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(in, "UTF-8"))) {
            char[] buf = new char[1024];
            int n;
            while ((n = r.read(buf)) >= 0) {
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }
}
