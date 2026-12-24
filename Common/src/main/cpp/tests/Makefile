# Host tests for the native code, not part of the Gradle build.
# Needs a C++26 compiler. The clang++ of the NDK works too:
#   make CXX="$ANDROID_HOME/ndk/<version>/toolchains/llvm/prebuilt/linux-x86_64/bin/clang++ --target=x86_64-linux-gnu"
CXX=clang++
SRC=..
OUT?=/tmp/juggluco-tests
CXXFLAGS=-std=c++26 -O1 -w -ffunction-sections -fdata-sections
# The definitions and include paths of the command line program in ../CMakeLists.txt
DEFS=-DNOLOG=1 -DRELEASE=1 -DNORAWSTREAM=1 -DRELEASEDIR=1 -DRELEASEID=1 -DDYNLINK -DUSE_MEAL -DNOTIMEOUT -DALWAYSPATH=1 -DNOJAVA -DNOTAPP -DDONT_USE_LIBREVIEW=1 -DLIBRE3=1 -DDEXCOM=1 -DSIBIONICS=1 -DUSE_SSL=1
INCLUDES=-I$(SRC) -I$(SRC)/cmdline -I$(SRC)/share -I$(SRC)/LibAscon/inc -I$(SRC)/include -I$(SRC)/curve/nanovg/src
# glucose.cpp needs most of the app; leaving out unused sections avoids linking the rest.
LINK=-fuse-ld=lld -Wl,--gc-sections

.PHONY: test
test: $(OUT)/trend_test $(OUT)/trend_test_xdrip
	$(OUT)/trend_test
	$(OUT)/trend_test_xdrip

$(OUT)/trend_test: trend_test.cpp $(SRC)/glucose.cpp Makefile
	mkdir -p $(OUT)
	$(CXX) $(CXXFLAGS) $(DEFS) $(INCLUDES) trend_test.cpp $(SRC)/glucose.cpp $(LINK) -o $@
$(OUT)/trend_test_xdrip: trend_test.cpp $(SRC)/glucose.cpp Makefile
	mkdir -p $(OUT)
	$(CXX) $(CXXFLAGS) $(DEFS) -DXDRIPARROWS=1 $(INCLUDES) trend_test.cpp $(SRC)/glucose.cpp $(LINK) -o $@
