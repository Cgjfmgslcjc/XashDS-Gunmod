#!/usr/bin/env python3
"""Apply the small, pinned-source changes required by the XashDS Android host."""

from pathlib import Path
import sys


def replace_once(path: Path, old: str, new: str) -> None:
    text = path.read_text(encoding="utf-8")
    count = text.count(old)
    if count != 1:
        raise SystemExit(f"{path}: expected exactly one patch anchor, found {count}")
    path.write_text(text.replace(old, new, 1), encoding="utf-8")


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_xash_dedicated.py <xash3d-source-root>")

    root = Path(sys.argv[1]).resolve()
    engine_wscript = root / "engine" / "wscript"
    host_c = root / "engine" / "common" / "host.c"
    if not engine_wscript.is_file() or not host_c.is_file():
        raise SystemExit(f"Not an Xash3D source tree: {root}")

    # Android normally disables LAUNCHER and therefore builds the dedicated
    # target as an executable. XashDS needs a dedicated-only shared library.
    replace_once(
        engine_wscript,
        "if bld.env.LAUNCHER:\n\t\t\tbld.shlib(\n",
        "if bld.env.LAUNCHER or (bld.env.DEST_OS == 'android' and bld.env.SERVER and not bld.env.CLIENT):\n\t\t\tbld.shlib(\n",
    )

    # Stop requests are consumed on the engine thread. Host_ExitInMain uses
    # longjmp and must never be called from the Android service thread.
    replace_once(
        host_c,
        "static jmp_buf return_from_main_buf;\n",
        """static jmp_buf return_from_main_buf;
static int xashds_quit_requested;

void EXPORT Host_RequestQuit( void )
{
	__atomic_store_n( &xashds_quit_requested, 1, __ATOMIC_RELEASE );
}

void EXPORT Host_ResetQuit( void )
{
	__atomic_store_n( &xashds_quit_requested, 0, __ATOMIC_RELEASE );
}
""",
    )

    replace_once(
        host_c,
        "static void Host_GetCommands( void )\n{\n\tchar *cmd;\n",
        """static void Host_GetCommands( void )
{
	char *cmd;

	if( __atomic_exchange_n( &xashds_quit_requested, 0, __ATOMIC_ACQ_REL ))
	{
		Cbuf_AddText( "quit\\n" );
		Cbuf_Execute();
	}
""",
    )

    print("Xash3D Dedicated Android patches applied.")


if __name__ == "__main__":
    main()
