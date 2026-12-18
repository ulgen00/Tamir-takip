/* Cihazio.exe: yanındaki gömülü Java ile programı konsol penceresi açmadan başlatır */
#include <windows.h>
#include <wchar.h>

int WINAPI wWinMain(HINSTANCE h, HINSTANCE p, LPWSTR cmd, int show) {
    wchar_t dir[MAX_PATH], line[4 * MAX_PATH + 512];
    DWORD n = GetModuleFileNameW(NULL, dir, MAX_PATH);
    if (n == 0 || n >= MAX_PATH) return 1;
    wchar_t *s = wcsrchr(dir, L'\\'); if (s) *s = 0;
    _snwprintf(line, sizeof(line) / sizeof(line[0]),
        L"\"%ls\\runtime\\bin\\javaw.exe\" -Dfile.encoding=UTF-8 -Dsun.java2d.d3d=false -Xmx768m"
        L" \"-Dcihazio.araclar=%ls\\araclar\" -cp \"%ls\\app\\*\" com.cepatolyesi.app.DesktopMainKt",
        dir, dir, dir);
    STARTUPINFOW si = { sizeof(si) }; PROCESS_INFORMATION pi;
    if (!CreateProcessW(NULL, line, NULL, NULL, FALSE, 0, NULL, dir, &si, &pi)) {
        MessageBoxW(NULL, L"Cihazio başlatılamadı. Klasördeki \"runtime\" klasörü silinmiş olabilir; zip'i yeniden açın.", L"Cihazio", MB_ICONERROR);
        return 1;
    }
    CloseHandle(pi.hThread); CloseHandle(pi.hProcess);
    return 0;
}
