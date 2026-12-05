package com.slimenull.customsidebuttonfunctions;

import com.slimenull.customsidebuttonfunctions.IShizukuShellCallback;
import com.slimenull.customsidebuttonfunctions.IShellTestCallback;

interface IShizukuShellService {
    void execute(String command, IShizukuShellCallback callback) = 1;
    oneway void executeTest(String command, IShellTestCallback callback) = 2;
    void destroy() = 16777114;
}
