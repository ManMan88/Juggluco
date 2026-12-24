// SPDX-License-Identifier: GPL-3.0-or-later
// Checks the trend names that other apps (AAPS, xDrip receivers, Nightscout) receive.
// Links the real glucose.cpp. Run on Linux: make -C Common/src/main/cpp/tests
#include <cmath>
#include <cstdio>
#include <string_view>

extern int getdeltaindex(float rate);
extern std::string_view getdeltaname(float rate);

// Same choice as in glucose.cpp
#ifdef XDRIPARROWS
static constexpr float doubleRate=3.5f;
#else
static constexpr float doubleRate=3.0f;
#endif

struct Trend { float rate; int index; std::string_view name; };

int main() {
    const float below=std::nextafter(doubleRate,0.0f); // just under the double arrow
    const Trend trends[]={
        {8.0f,1,"DoubleUp"},
        {doubleRate,1,"DoubleUp"},
        {below,2,"SingleUp"},
        {2.5f,2,"SingleUp"},
        {2.0f,2,"SingleUp"},
        {1.5f,3,"FortyFiveUp"},
        {1.0f,3,"FortyFiveUp"},
        {0.5f,4,"Flat"},
        {0.0f,4,"Flat"},
        {-0.5f,4,"Flat"},
        {-1.0f,5,"FortyFiveDown"},
        {-1.5f,5,"FortyFiveDown"},
        {-2.0f,6,"SingleDown"},
        {-2.5f,6,"SingleDown"},
        {-below,6,"SingleDown"},
        {-doubleRate,7,"DoubleDown"},
        {-8.0f,7,"DoubleDown"},
        {NAN,0,""},
    };
    int failed=0;
    for(const auto &t:trends) {
        const int index=getdeltaindex(t.rate);
        const std::string_view name=getdeltaname(t.rate);
        if(index!=t.index||name!=t.name) {
            ++failed;
            printf("FAIL rate %.7g: expected %d \"%s\", got %d \"%s\"\n",t.rate,t.index,t.name.data(),index,name.data());
            }
        }
    // A fall must give the mirror image of the same rise: 1<->7, 2<->6, 3<->5, 4<->4.
    for(int i=0;i<=800;++i) {
        const float rate=i/100.0f;
        const int up=getdeltaindex(rate),down=getdeltaindex(-rate);
        if(up+down!=8) {
            ++failed;
            printf("FAIL not symmetric at %g: up %d, down %d\n",rate,up,down);
            break;
            }
        }
    printf("trend_test (double arrow from %g): %s\n",doubleRate,failed?"FAILED":"passed");
    return failed?1:0;
    }
