package com.brick.f7booster;
interface IReadService {
    void destroy() = 16777114;
    String open() = 1;
    String snapshot(String nonce) = 2;
    void cancel(String nonce) = 3;
}
