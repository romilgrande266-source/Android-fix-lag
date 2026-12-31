package com.ayoslag.app;

interface IShellService {
    // 16777114 ang code na hinihingi ng Shizuku para sa destroy
    void destroy() = 16777114;
    String run(String script) = 1;
}
