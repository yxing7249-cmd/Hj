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

static int ufd = -1;

static int emit(unsigned short type, unsigned short code, int value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = type; ev.code = code; ev.value = value;
    return write(ufd, &ev, sizeof(ev)) == sizeof(ev) ? 0 : -1;
}
static int sync_event(void) { return emit(EV_SYN, SYN_REPORT, 0); }

static int setup_mouse(void) {
    ufd = open(DEVICE, O_WRONLY | O_NONBLOCK);
    if (ufd < 0) { perror("open /dev/uinput"); return -1; }
    if (ioctl(ufd, UI_SET_EVBIT, EV_KEY) < 0 ||
        ioctl(ufd, UI_SET_EVBIT, EV_REL) < 0 ||
        ioctl(ufd, UI_SET_KEYBIT, BTN_LEFT) < 0 ||
        ioctl(ufd, UI_SET_KEYBIT, BTN_RIGHT) < 0 ||
        ioctl(ufd, UI_SET_KEYBIT, BTN_MIDDLE) < 0 ||
        ioctl(ufd, UI_SET_RELBIT, REL_X) < 0 ||
        ioctl(ufd, UI_SET_RELBIT, REL_Y) < 0 ||
        ioctl(ufd, UI_SET_RELBIT, REL_WHEEL) < 0) {
        perror("uinput capability setup"); close(ufd); return -1;
    }
    struct uinput_user_dev dev;
    memset(&dev, 0, sizeof(dev));
    snprintf(dev.name, UINPUT_MAX_NAME_SIZE, "NEXUS Wireless Mouse");
    dev.id.bustype = BUS_USB; dev.id.vendor = 0x1209; dev.id.product = 0x4e58; dev.id.version = 1;
    if (write(ufd, &dev, sizeof(dev)) != sizeof(dev) || ioctl(ufd, UI_DEV_CREATE) < 0) {
        perror("create uinput device"); close(ufd); return -1;
    }
    usleep(300000);
    return 0;
}

static void handle_client(int fd) {
    char buf[256]; size_t used = 0;
    for (;;) {
        ssize_t n = read(fd, buf + used, sizeof(buf) - used - 1);
        if (n <= 0) break;
        used += (size_t)n; buf[used] = 0;
        char *line;
        while ((line = strchr(buf, '\n')) != NULL) {
            *line = 0;
            char op = 0; int a = 0, b = 0;
            if (sscanf(buf, " %c %d %d", &op, &a, &b) >= 2) {
                if (op == 'M') { emit(EV_REL, REL_X, a); emit(EV_REL, REL_Y, b); sync_event(); }
                else if (op == 'B') {
                    unsigned short key = a == 1 ? BTN_LEFT : (a == 2 ? BTN_RIGHT : BTN_MIDDLE);
                    emit(EV_KEY, key, b ? 1 : 0); sync_event();
                } else if (op == 'W') { emit(EV_REL, REL_WHEEL, a); sync_event(); }
                else if (op == 'Q') { close(fd); return; }
            }
            size_t remain = used - (size_t)(line + 1 - buf);
            memmove(buf, line + 1, remain); used = remain; buf[used] = 0;
        }
        if (used >= sizeof(buf) - 1) used = 0;
    }
}

int main(void) {
    signal(SIGPIPE, SIG_IGN);
    if (setup_mouse() < 0) return 2;
    int server = socket(AF_INET, SOCK_STREAM, 0);
    if (server < 0) { perror("socket"); return 3; }
    int yes = 1; setsockopt(server, SOL_SOCKET, SO_REUSEADDR, &yes, sizeof(yes));
    struct sockaddr_in addr;
    memset(&addr, 0, sizeof(addr));
    addr.sin_family = AF_INET; addr.sin_addr.s_addr = htonl(INADDR_ANY); addr.sin_port = htons(PORT);
    if (bind(server, (struct sockaddr *)&addr, sizeof(addr)) < 0 || listen(server, 2) < 0) {
        perror("bind/listen"); return 4;
    }
    for (;;) {
        int client = accept(server, NULL, NULL);
        if (client < 0) { if (errno == EINTR) continue; perror("accept"); break; }
        handle_client(client); close(client);
    }
    ioctl(ufd, UI_DEV_DESTROY); close(ufd); close(server);
    return 0;
}
