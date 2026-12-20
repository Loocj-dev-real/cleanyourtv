#!/usr/bin/env bash
# Khôi phục TV TCL sau khi chạy quy trình tối ưu trong `2.md`. Không uninstall, không root, không flash;
# chỉ đảo lại các thay đổi do quy trình đó tạo ra. Mọi thứ đụng vào TV đều có bản ghi ở đây.
#
# Cách dùng:
#   TV_HOST=<tv ip> restore_tcl_tv.sh [backup_tcl_packages.txt]
#
# File backup (mỗi dòng một mục, `#` để comment) do bước Backup của 2.md ghi ra, với các dòng:
#   DISABLED <pkg>                 -> pm enable --user 0 <pkg>
#   APPOP <pkg> <op> <mode>        -> cmd appops set <pkg> <op> <mode>   (mode cũ, thường default)
#   INACTIVE <pkg> <true|false>    -> am set-inactive <pkg> <mode>
#   SETTING <namespace> <key> <v>  -> settings put <namespace> <key> <v> (giá trị cũ)
#   DNS_MODE <old mode>            -> settings put global private_dns_mode <old mode>
#   DNS_SPEC <old spec>            -> settings put global private_dns_specifier <old spec> (xóa nếu 'none')
#
# Thiếu file backup vẫn chạy được: script chỉ in hướng dẫn và thoát 0, không gửi lệnh nào tới TV.
set -euo pipefail
export LC_ALL=C

BACKUP="${1:-backup_tcl_packages.txt}"
HOST="${TV_HOST:-}"

if [ ! -f "$BACKUP" ]; then
  echo "Không thấy $BACKUP — không gửi lệnh tới TV. Tạo backup trước khi đụng TV (xem 2.md)." >&2
  exit 0
fi
if [ -z "$HOST" ]; then
  echo "Cần TV_HOST=<tv ip> (ví dụ TV_HOST=192.168.1.50)." >&2
  exit 2
fi

adb connect "$HOST:5555" >/dev/null 2>&1 || true
adb -s "$HOST:5555" shell true >/dev/null 2>&1 || {
  echo "Không kết nối được $HOST:5555 — kiểm tra ADB trên TV." >&2
  exit 1
}

sh() { adb -s "$HOST:5555" shell "$@"; }

while IFS= read -r line || [ -n "$line" ]; do
  case "$line" in
    ''|'#'*) continue ;;
  esac
  # shellcheck disable=SC2086
  set -- $line
  case "$1" in
    DISABLED)
      [ "$#" -eq 2 ] || continue
      sh "pm enable --user 0 $2" ;;
    APPOP)
      [ "$#" -eq 4 ] || continue
      sh "cmd appops set $2 $3 $4" ;;
    INACTIVE)
      [ "$#" -eq 3 ] || continue
      sh "am set-inactive $2 $3" ;;
    SETTING)
      [ "$#" -eq 4 ] || continue
      sh "settings put $2 $3 $4" ;;
    DNS_MODE)
      [ "$#" -eq 2 ] || continue
      sh "settings put global private_dns_mode $2" ;;
    DNS_SPEC)
      [ "$#" -eq 2 ] || continue
      if [ "$2" = none ]; then
        sh "settings delete global private_dns_specifier"
      else
        sh "settings put global private_dns_specifier $2"
      fi ;;
    *)
      echo "Dòng không hiểu, bỏ qua: $line" >&2 ;;
  esac
done < "$BACKUP"

echo "Đã khôi phục các mục trong $BACKUP. Khởi động lại TV rồi kiểm tra HDMI/âm thanh/remote/Home."
