// Device-side frame telemetry. Keep the desktop engine's fixed 30 Hz time step
// intact. Android is asked for a 60 Hz surface; the request is not evidence of
// delivered frames. Report successful swaps and hardware presentation timestamps
// separately. Never count a planned deadline, offscreen render or repeated VSYNC.
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <android/native_window.h>
#include <android/log.h>
#include <dlfcn.h>
#include <stdint.h>
#include <stdbool.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"purble-perf",__VA_ARGS__)
#define WINDOW 180
typedef struct {int64_t last,periods[WINDOW],total;unsigned count;} Series;
static struct {
    EGLSurface surface;
    PFNEGLGETNEXTFRAMEIDANDROIDPROC next;
    PFNEGLGETFRAMETIMESTAMPSANDROIDPROC query;
    bool enabled,inflight;
    EGLuint64KHR pending[16],current;unsigned head,n;
    unsigned missing;
    Series swap,present;
} meter;
void d3d_reset_frame_clock(void);
static int compare_time(const void *a,const void *b){
    int64_t x=*(const int64_t*)a,y=*(const int64_t*)b;return (x>y)-(x<y);
}
static void record(Series *s,int64_t t,const char *kind){
    int64_t dt=t-s->last;s->last=t;
    if(t<=0||dt<=0||dt==t)return;
    s->periods[s->count++]=dt;s->total+=dt;
    if(s->count<WINDOW)return;
    qsort(s->periods,WINDOW,sizeof(int64_t),compare_time);
    unsigned over=0;for(unsigned i=0;i<WINDOW;i++)if(s->periods[i]>25000000LL)++over;
    LOG("%s n=%u elapsedMs=%.2f fps=%.2f p50Ms=%.2f p95Ms=%.2f p99Ms=%.2f maxMs=%.2f over25Ms=%u unavailableTimestamps=%u",
        kind,s->count,s->total/1e6,(double)s->count*1e9/s->total,
        s->periods[(WINDOW*50-1)/100]/1e6,s->periods[(WINDOW*95-1)/100]/1e6,
        s->periods[(WINDOW*99-1)/100]/1e6,s->periods[WINDOW-1]/1e6,over,meter.missing);
    s->total=0;s->count=0;
}
void pp_surface_changed(ANativeWindow *w){
    memset(&meter,0,sizeof(meter));d3d_reset_frame_clock();
    if(!w)return;
    typedef int32_t (*SetRateWithStrategy)(ANativeWindow *,float,int8_t,int8_t);
    typedef int32_t (*SetRate)(ANativeWindow *,float,int8_t);
    SetRateWithStrategy strategy=(SetRateWithStrategy)dlsym(
        RTLD_DEFAULT,"ANativeWindow_setFrameRateWithChangeStrategy");
    SetRate rate=(SetRate)dlsym(RTLD_DEFAULT,"ANativeWindow_setFrameRate");
    // Compatibility DEFAULT and ONLY_IF_SEAMLESS: request 60 Hz without
    // imposing a display-mode transition a device cannot perform cleanly.
    if(strategy||rate){
        int32_t status=strategy?strategy(w,60.0f,0,0):rate(w,60.0f,0);
        LOG("Android surface request=60 Hz status=%d original fixed step=30 Hz",status);
    }else LOG("60 Hz target: platform frame-rate hint unavailable, using EGL VSync");
}
static void setup(EGLDisplay display,EGLSurface surface){
    memset(&meter,0,sizeof(meter));meter.surface=surface;
    // Production swaps should not query EGL/BufferQueue for an ID and
    // presentation timestamp every frame. Keep lightweight swap timing and
    // make hardware timestamps an explicit opt-in.
    const char *timing=getenv("PURBLE_DISPLAY_TIMING");
    if(!timing||strcmp(timing,"1")!=0)return;
    const char *ext=eglQueryString(display,EGL_EXTENSIONS);
    if(!ext||!strstr(ext,"EGL_ANDROID_get_frame_timestamps"))return;
    PFNEGLGETFRAMETIMESTAMPSUPPORTEDANDROIDPROC supports=(PFNEGLGETFRAMETIMESTAMPSUPPORTEDANDROIDPROC)eglGetProcAddress("eglGetFrameTimestampSupportedANDROID");
    meter.next=(PFNEGLGETNEXTFRAMEIDANDROIDPROC)eglGetProcAddress("eglGetNextFrameIdANDROID");
    meter.query=(PFNEGLGETFRAMETIMESTAMPSANDROIDPROC)eglGetProcAddress("eglGetFrameTimestampsANDROID");
    if(!supports||!meter.next||!meter.query)return;
    meter.enabled=eglSurfaceAttrib(display,surface,EGL_TIMESTAMPS_ANDROID,EGL_TRUE)&&
        supports(display,surface,EGL_DISPLAY_PRESENT_TIME_ANDROID);
    if(!meter.enabled)eglGetError();
    LOG("Display timestamp support=%s",meter.enabled?"yes":"no");
}
void pp_before_swap(EGLDisplay display,EGLSurface surface){
    if(surface!=meter.surface)setup(display,surface);
    meter.inflight=meter.enabled&&meter.next(display,surface,&meter.current);
    if(meter.enabled&&!meter.inflight){eglGetError();meter.missing++;}
}
void pp_after_swap(EGLDisplay display,EGLSurface surface,const struct timespec *now){
    record(&meter.swap,(int64_t)now->tv_sec*1000000000LL+now->tv_nsec,"swap-return");
    if(!meter.inflight||surface!=meter.surface)return;
    meter.pending[(meter.head+meter.n)%16]=meter.current;meter.n++;
    // Query old frame IDs only, with no synchronous wait on GPU completion.
    const EGLint point=EGL_DISPLAY_PRESENT_TIME_ANDROID;
    while(meter.n>=5){
        EGLnsecsANDROID ts=EGL_TIMESTAMP_PENDING_ANDROID;
        EGLBoolean ok=meter.query(display,surface,meter.pending[meter.head],1,&point,&ts);
        if(ok&&ts==EGL_TIMESTAMP_PENDING_ANDROID&&meter.n<16)break;
        if(!ok){eglGetError();meter.missing++;}
        else if(ts>0)record(&meter.present,ts,"display-present");
        else meter.missing++;
        meter.head=(meter.head+1)%16;meter.n--;
    }
}
