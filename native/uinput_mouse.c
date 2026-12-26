#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <linux/uinput.h>
#include <netinet/in.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <unistd.h>
#define PORT 43822
#define DEVICE "/dev/uinput"
static int ufd=-1;
static int emit(unsigned short t,unsigned short c,int v){struct input_event e;memset(&e,0,sizeof(e));e.type=t;e.code=c;e.value=v;return write(ufd,&e,sizeof(e))==sizeof(e)?0:-1;}
static void sync_event(void){emit(EV_SYN,SYN_REPORT,0);}
static int setup_mouse(void){
 ufd=open(DEVICE,O_WRONLY|O_NONBLOCK);if(ufd<0){perror("open /dev/uinput");return -1;}
 if(ioctl(ufd,UI_SET_EVBIT,EV_KEY)<0||ioctl(ufd,UI_SET_EVBIT,EV_REL)<0||ioctl(ufd,UI_SET_KEYBIT,BTN_LEFT)<0||ioctl(ufd,UI_SET_KEYBIT,BTN_RIGHT)<0||ioctl(ufd,UI_SET_KEYBIT,BTN_MIDDLE)<0||ioctl(ufd,UI_SET_RELBIT,REL_X)<0||ioctl(ufd,UI_SET_RELBIT,REL_Y)<0||ioctl(ufd,UI_SET_RELBIT,REL_WHEEL)<0){perror("uinput capabilities");close(ufd);return -1;}
 struct uinput_user_dev d;memset(&d,0,sizeof(d));snprintf(d.name,UINPUT_MAX_NAME_SIZE,"NEXUS Wireless Mouse");d.id.bustype=BUS_USB;d.id.vendor=0x1209;d.id.product=0x4e58;d.id.version=1;
 if(write(ufd,&d,sizeof(d))!=sizeof(d)||ioctl(ufd,UI_DEV_CREATE)<0){perror("uinput create");close(ufd);return -1;}usleep(300000);return 0;
}
static int auth(int fd,const char*token){char line[160];size_t n=0;while(n<sizeof(line)-1){char ch;ssize_t r=read(fd,&ch,1);if(r<=0)return 0;if(ch=='\n')break;line[n++]=ch;}line[n]=0;char expected[180];snprintf(expected,sizeof(expected),"AUTH %s",token);return strcmp(line,expected)==0;}
static void client_loop(int fd,const char*token){
 if(!auth(fd,token)){close(fd);return;}write(fd,"OK\n",3);
 char buf[512];size_t used=0;
 for(;;){ssize_t n=read(fd,buf+used,sizeof(buf)-used-1);if(n<=0)break;used+=(size_t)n;buf[used]=0;char*line;
  while((line=strchr(buf,'\n'))!=NULL){*line=0;char op=0;int a=0,b=0;if(sscanf(buf," %c %d %d",&op,&a,&b)>=2){
   if(op=='M'){emit(EV_REL,REL_X,a);emit(EV_REL,REL_Y,b);sync_event();}
   else if(op=='B'){unsigned short k=a==1?BTN_LEFT:(a==2?BTN_RIGHT:BTN_MIDDLE);emit(EV_KEY,k,b?1:0);sync_event();}
   else if(op=='W'){emit(EV_REL,REL_WHEEL,a);sync_event();}
   else if(op=='Q'){close(fd);return;}}
   size_t rem=used-(size_t)(line+1-buf);memmove(buf,line+1,rem);used=rem;buf[used]=0;}
  if(used>=sizeof(buf)-1)used=0;
 }
 emit(EV_KEY,BTN_LEFT,0);emit(EV_KEY,BTN_RIGHT,0);emit(EV_KEY,BTN_MIDDLE,0);sync_event();
}
int main(int argc,char**argv){
 if(argc!=2||strlen(argv[1])<24){fprintf(stderr,"usage: nexus_uinput_mouse <auth-token>\n");return 1;}signal(SIGPIPE,SIG_IGN);if(setup_mouse()<0)return 2;
 int s=socket(AF_INET,SOCK_STREAM,0);if(s<0){perror("socket");return 3;}int yes=1;setsockopt(s,SOL_SOCKET,SO_REUSEADDR,&yes,sizeof(yes));
 struct sockaddr_in a;memset(&a,0,sizeof(a));a.sin_family=AF_INET;a.sin_addr.s_addr=htonl(INADDR_ANY);a.sin_port=htons(PORT);
 if(bind(s,(struct sockaddr*)&a,sizeof(a))<0||listen(s,1)<0){perror("bind/listen");return 4;}
 for(;;){int fd=accept(s,NULL,NULL);if(fd<0){if(errno==EINTR)continue;perror("accept");break;}client_loop(fd,argv[1]);close(fd);}
 ioctl(ufd,UI_DEV_DESTROY);close(ufd);close(s);return 0;
}
