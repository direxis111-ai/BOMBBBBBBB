package pl.spotifylyrics;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import java.util.ArrayList;

public final class WindowTitle {
    private WindowTitle() {
    }

    public static boolean supported() {
        return Platform.isWindows();
    }

    public static String find() {
        if (!WindowTitle.supported()) {
            return null;
        }
        ArrayList<String> titles = new ArrayList<>();
        try {
            User32.INSTANCE.EnumWindows((hwnd, data) -> {
                char[] buf = new char[512];
                int len = User32.INSTANCE.GetWindowText(hwnd, buf, 512);
                if (len <= 0) {
                    return true;
                }
                String title = new String(buf, 0, len);
                if (!title.contains(" - ") && !title.startsWith("Spotify")) {
                    return true;
                }
                if (WindowTitle.isSpotify(hwnd)) {
                    titles.add(title);
                }
                return true;
            }, null);
        }
        catch (Throwable t) {
            return null;
        }
        for (String t : titles) {
            if (!t.contains(" - ")) continue;
            return t;
        }
        return titles.isEmpty() ? null : titles.get(0);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static boolean isSpotify(WinDef.HWND hwnd) {
        IntByReference pid = new IntByReference();
        User32.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
        WinNT.HANDLE h = Kernel32.INSTANCE.OpenProcess(4096, false, pid.getValue());
        if (h == null) {
            return false;
        }
        try {
            char[] path = new char[1024];
            IntByReference size = new IntByReference(1024);
            if (!Kernel32.INSTANCE.QueryFullProcessImageName(h, 0, path, size)) {
                boolean bl = false;
                return bl;
            }
            boolean bl = new String(path, 0, size.getValue()).toLowerCase().endsWith("spotify.exe");
            return bl;
        }
        finally {
            Kernel32.INSTANCE.CloseHandle(h);
        }
    }
}

