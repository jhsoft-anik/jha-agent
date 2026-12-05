#!/bin/sh
# JHA Agent spike: make the x86-64 Android build-tools run on this arm64 phone.
# Used only inside the proot Ubuntu container (via `adev`), never on a normal PC.
set -eu

SDK="${ANDROID_HOME:-/root/android-sdk}"
BT="$SDK/build-tools/36.0.0"
QEMU=/data/data/ai.antigem/files/usr/bin/qemu-x86_64
X86_LIB=/usr/x86_64-linux-gnu

[ -x "$QEMU" ] || { echo "qemu-x86_64 not found: $QEMU" >&2; exit 1; }
[ -d "$BT" ] || { echo "build-tools not found: $BT" >&2; exit 1; }

for tool in aapt aidl zipalign; do
    [ -f "$BT/$tool" ] || continue
    if [ ! -f "$BT/$tool.x86_64" ]; then
        mv "$BT/$tool" "$BT/$tool.x86_64"
    fi
    cat > "$BT/$tool" <<EOF
#!/bin/sh
exec $QEMU -L $X86_LIB $BT/$tool.x86_64 "\$@"
EOF
    chmod 755 "$BT/$tool"
    echo "wrapped $tool"
done
