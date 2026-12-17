// Windows extended dialog templates, little-endian. Original control IDs,
// UTF-16 captions, styles and dialog units stay tied to the guest resource.
#include <stdint.h>
#include <stddef.h>
#include <stdbool.h>
#include <string.h>
#define PP_CONTROLS 64
typedef struct {uint16_t ordinal,n;const uint8_t *s;} PpLabel;
typedef struct {
    uint32_t id,style,exstyle,help;int16_t x,y,w,h;PpLabel klass,title;
} PpControl;
typedef struct {
    PpControl dialog,controls[PP_CONTROLS];PpLabel menu,font;
    uint16_t count,size,weight;uint8_t italic,charset;
} PpTemplate;
typedef struct {const uint8_t *bytes;size_t n,pos;bool failed;} PpCursor;
static const uint8_t *pp_take(PpCursor *p,size_t n){
    if(p->failed||p->pos>p->n||n>p->n-p->pos){p->failed=true;return NULL;}
    const uint8_t *at=p->bytes+p->pos;p->pos+=n;return at;
}
static uint16_t pp_u16(PpCursor *p){
    const uint8_t *b=pp_take(p,2);return b?(uint16_t)(b[0]|b[1]<<8):0;
}
static uint32_t pp_u32(PpCursor *p){
    uint32_t low=pp_u16(p),high=pp_u16(p);return low|(high<<16);
}
static PpLabel pp_label(PpCursor *p,bool ordinal){
    PpLabel out={0};size_t start=p->pos;uint16_t first=pp_u16(p);
    if(ordinal&&first==0xffff){out.ordinal=pp_u16(p);return out;}
    while(!p->failed&&first){
        if(out.n>=4096){p->failed=true;return out;}
        out.n++;first=pp_u16(p);
    }
    if(!p->failed)out.s=p->bytes+start;
    return out;
}
static void pp_unit_rect(PpCursor *p,PpControl *c){
    c->x=(int16_t)pp_u16(p);c->y=(int16_t)pp_u16(p);
    c->w=(int16_t)pp_u16(p);c->h=(int16_t)pp_u16(p);
}
static bool pp_parse_dialog(const uint8_t *data,size_t bytes,PpTemplate *out){
    if(!data||!out||bytes<26)return false;
    PpCursor p={data,bytes,0,false};memset(out,0,sizeof(*out));
    if(pp_u16(&p)!=1||pp_u16(&p)!=0xffff)return false;
    PpControl *dlg=&out->dialog;
    dlg->help=pp_u32(&p);dlg->exstyle=pp_u32(&p);dlg->style=pp_u32(&p);
    out->count=pp_u16(&p);if(out->count>PP_CONTROLS)return false;
    pp_unit_rect(&p,dlg);
    out->menu=pp_label(&p,true);dlg->klass=pp_label(&p,true);dlg->title=pp_label(&p,false);
    if(dlg->style&0x40){
        out->size=pp_u16(&p);out->weight=pp_u16(&p);
        uint16_t packed=pp_u16(&p);out->italic=packed;out->charset=packed>>8;
        out->font=pp_label(&p,false);
    }
    for(unsigned j=0;j<out->count&&!p.failed;++j){
        if(p.pos%4)pp_take(&p,4-p.pos%4);
        PpControl *c=out->controls+j;
        c->help=pp_u32(&p);c->exstyle=pp_u32(&p);c->style=pp_u32(&p);
        pp_unit_rect(&p,c);c->id=pp_u32(&p);
        c->klass=pp_label(&p,true);c->title=pp_label(&p,true);
        uint16_t extra=pp_u16(&p);if(extra)pp_take(&p,extra);
    }
    return !p.failed;
}
