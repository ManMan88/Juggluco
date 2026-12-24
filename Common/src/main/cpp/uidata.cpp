/*      This file is part of Juggluco, an Android app to receive and display         */
/*      glucose values from Freestyle Libre 2 and 3 sensors.                         */
/*                                                                                   */
/*      Juggluco is free software: you can redistribute it and/or modify             */
/*      it under the terms of the GNU General Public License as published            */
/*      by the Free Software Foundation, either version 3 of the License, or         */
/*      (at your option) any later version.                                          */
/*                                                                                   */
/*      Juggluco is distributed in the hope that it will be useful, but              */
/*      WITHOUT ANY WARRANTY; without even the implied warranty of                   */
/*      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.                         */
/*      See the GNU General Public License for more details.                         */
/*                                                                                   */
/*      You should have received a copy of the GNU General Public License            */
/*      along with Juggluco. If not, see <https://www.gnu.org/licenses/>.            */

// Snapshots of the readings for the phone screens.
// Readings are tested with valid(0): with another argument valid() can write a repaired time to the file.

#include <math.h>
#include <time.h>
#include <vector>
#include "fromjava.h"
#include "settings/settings.hpp"
#include "sensoren.hpp"
#include "calibrate/Calibrator.hpp"
#include "secs.h"

extern Sensoren *sensors;

enum ReadingKind {STREAM=0,HISTORY=1,SCANS=2};

// time<<32 | sensor index<<16 | glucose in mg/L
static jlong packreading(uint32_t tim,int sensorindex,double mgdL) {
    return (static_cast<jlong>(tim)<<32)|(static_cast<jlong>(sensorindex&0xFFFF)<<16)|(static_cast<jlong>(lround(mgdL*10.0))&0xFFFF);
    }

template <typename DT,typename Cali>
static double shownvalue(Cali &cali,const DT &item) {
    if(settings->data()->DoCalibrate) {
        const double calibrated=cali.calibrateONE(item,settings->data()->CalibratePast);
        if(!isnan(calibrated))
            return round(calibrated);
        }
    return item.getmgdL();
    }

static void addscans(std::vector<jlong> &out,const SensorGlucoseData *sens,int index,std::span<const ScanData> data,uint32_t start,uint32_t end) {
    auto cali=make_calibrator<ScanData>(sens);
    for(const ScanData &item:data) {
        if(item.valid(0)&&item.t>=start&&item.t<=end)
            out.push_back(packreading(item.t,index,shownvalue(cali,item)));
        }
    }

static void addhistory(std::vector<jlong> &out,const SensorGlucoseData *sens,int index,uint32_t start,uint32_t end) {
    auto cali=make_calibrator<Glucose>(sens);
    const int last=std::min(sens->getAllendhistory(),sens->maxpos());
    for(int pos=std::max(0,(int)sens->getstarthistory());pos<last;++pos) {
        const Glucose *item=sens->getglucose(pos);
        if(item->valid()&&item->gettime()>=start&&item->gettime()<=end)
            out.push_back(packreading(item->gettime(),index,shownvalue(cali,*item)));
        }
    }

extern "C" JNIEXPORT jlongArray JNICALL fromjava(uiReadings)(JNIEnv *env,jclass,jint kind,jlong startsec,jlong endsec) {
    std::vector<jlong> out;
    if(sensors&&startsec>=0&&endsec>startsec&&endsec<=UINT32_MAX) {
        const uint32_t start=startsec,end=endsec;
        for(const int index:sensors->shownSensorsInPeriod(start,end)) {
            const SensorGlucoseData *sens=std::as_const(*sensors).getSensorData(index);
            if(!sens)
                continue;
            switch(kind) {
                case STREAM: addscans(out,sens,index,sens->getPolldata(),start,end);break;
                case HISTORY: addhistory(out,sens,index,start,end);break;
                case SCANS: addscans(out,sens,index,sens->getScandata(),start,end);break;
                }
            }
        }
    jlongArray res=env->NewLongArray(out.size());
    if(res&&!out.empty())
        env->SetLongArrayRegion(res,0,out.size(),out.data());
    return res;
    }

// {in use, sensor generation, start, expected end, time of the last reading, warm-up in minutes, sensor index}; times in seconds.
// Empty when there never was a sensor.
extern "C" JNIEXPORT jlongArray JNICALL fromjava(uiSensor)(JNIEnv *env,jclass) {
    if(!sensors)
        return env->NewLongArray(0);
    const auto lasttime=[](const SensorGlucoseData *sens)->uint32_t {
        const auto data=sens->getPolldata();
        for(auto it=data.rbegin();it!=data.rend();++it) {
            if(it->valid(0))
                return it->t;
            }
        return 0;
        };
    const uint32_t now=time(nullptr);
    const Sensoren &all=*sensors;
    int best=-1;
    uint32_t bestlast=0,beststart=0;
    for(const int index:sensors->bluetoothactive(now-daysecs,now)) {
        if(const SensorGlucoseData *sens=all.getSensorData(index)) {
            const uint32_t last=lasttime(sens),start=sens->getstarttime();
            if(best<0||last>bestlast||(last==bestlast&&start>beststart)) {
                best=index;
                bestlast=last;
                beststart=start;
                }
            }
        }
    const bool used=best>=0;
    if(!used)
        best=all.last();
    const SensorGlucoseData *sens=best<0?nullptr:all.getSensorData(best);
    if(!sens)
        return env->NewLongArray(0);
    const jlong values[]={used,sens->getSensorgen2(),sens->getstarttime(),sens->expectedEndTime(),used?bestlast:lasttime(sens),sens->getWarmupMIN(),best};
    jlongArray res=env->NewLongArray(std::size(values));
    if(res)
        env->SetLongArrayRegion(res,0,std::size(values),values);
    return res;
    }
