// Standalone ABI smoke test for the pinned 64-bit TB375FC build.
#include <stdio.h>
#include <stdlib.h>
#include <dlfcn.h>
#include <stdint.h>
#include <assert.h>
struct result {void *map; void *reserved[3]; uint32_t error; uintptr_t tail[8];};
typedef struct result (*loadfn)(const void*, const char*);
typedef int (*mapfn)(void*,int,int,int*,unsigned*);
struct lib {loadfn load; mapfn map;};
static struct lib openlib(const char *file){
 void *lib=dlopen(file,RTLD_NOW|RTLD_LOCAL);
 if(!lib){puts(dlerror());exit(2);}
 struct lib l={dlsym(lib,"_ZN7android12KeyLayoutMap12loadContentsERKNSt3__112basic_stringIcNS1_11char_traitsIcEENS1_9allocatorIcEEEEPKc"),dlsym(lib,"_ZNK7android12KeyLayoutMap6mapKeyEiiPiPj")};
 assert(l.load&&l.map);return l;
}
int main(){
 struct lib a=openlib("/system/lib64/libinput.so"),b=openlib("/data/local/tmp/tbp-test/libinput-pen.so");
 assert(a.map!=b.map);
 uintptr_t name[3]={0};
 const char *layouts[]={"key usage 0x0c0601 F24\n","key 194 F24\nkey 116 POWER WAKE\nkey 30 A\nkey 240 UNKNOWN\n","key usage 0x0c0601 STYLUS_BUTTON_PRIMARY\n","\n"};
 int usage[]={0,0xc0600,0xc0601,0xc0602,0xc0603,0xc0604,0x70004,0x70073};
 int n=0,changed=0;
 for(int k=0;k<4;k++){
  struct result x=a.load(name,layouts[k]),y=b.load(name,layouts[k]);
  if(x.error||y.error||!x.map||!y.map){printf("layout %d load failed\n",k);return 2;}
  for(int scan=0;scan<=767;scan++)for(int j=0;j<8;j++){
   unsigned fx=77,fy=78;int cx=-1,cy=-2;
   int r=a.map(x.map,scan,usage[j],&cx,&fx),s=b.map(y.map,scan,usage[j],&cy,&fy);
   if(r!=s||fx!=fy||cy!=((cx==337&&j==2)?601:cx)){printf("FAIL %d %d %d %d %d\n",k,scan,j,cx,cy);return 1;}
   if(k==0&&j==2&&scan==240){printf("double %d => %d\n",cx,cy);assert(cy==601);}
   if(cx!=cy)changed++;
   n++;
  }
 }
 printf("OK %d comparisons %d matches\n",n,changed);return 0;
}
