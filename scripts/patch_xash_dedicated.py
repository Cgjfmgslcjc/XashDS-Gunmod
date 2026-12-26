#!/usr/bin/env python3
"""Apply the small, current-upstream changes required by the XashDS Android host."""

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

    # Older Xash3D revisions build the server target as an executable
    # on every platform. Android needs a dedicated-only shared library so the
    # Java service can host it in-process through JNI.
    legacy_server_target = """\t\tbld.program(
\t\t\tsource = server_source,
\t\t\ttarget = 'xash',
\t\t\tuse = server_libs,
\t\t\tincludes = includes,
\t\t\tdefines = 'XASH_ENABLE_MAIN=1 XASH_DEDICATED=1',
\t\t\trpath = bld.env.DEFAULT_RPATH,
\t\t\tinstall_path = bld.env.BINDIR,
\t\t)
"""
    modern_launcher_gate = "\t\tif bld.env.LAUNCHER:\n"
    wscript = engine_wscript.read_text(encoding="utf-8")
    if wscript.count(legacy_server_target) == 1:
        wscript = wscript.replace(
            legacy_server_target,
            """\t\tif bld.env.DEST_OS == 'android':
\t\t\tbld.shlib(
\t\t\t\tsource = server_source,
\t\t\t\ttarget = 'xash_ded',
\t\t\t\tuse = server_libs,
\t\t\t\tincludes = includes,
\t\t\t\tdefines = 'XASH_DEDICATED=1',
\t\t\t\trpath = bld.env.DEFAULT_RPATH,
\t\t\t\tinstall_path = bld.env.LIBDIR,
\t\t\t)
\t\telse:
""" + legacy_server_target,
            1,
        )
    elif wscript.count(modern_launcher_gate) == 1:
        # Newer Xash3D revisions already provide a shared dedicated target
        # when LAUNCHER is enabled. Force that target for Android so JNI can
        # load libxash_ded.so in-process.
        wscript = wscript.replace(
            modern_launcher_gate,
            "\t\tif bld.env.LAUNCHER or bld.env.DEST_OS == 'android':\n",
            1,
        )
    else:
        raise SystemExit(
            f"{engine_wscript}: unsupported dedicated-server target layout; "
            "expected one known legacy or modern anchor"
        )
    engine_wscript.write_text(wscript, encoding="utf-8")

    # Stop requests are consumed on the engine thread. Host_ExitInMain uses
    # longjmp and must never be called from the Android service thread.
    replace_once(
        host_c,
        "static jmp_buf return_from_main_buf;\n",
        """static jmp_buf return_from_main_buf;
static int xashds_quit_requested;

void EXPORT Host_RequestQuit( void );
void EXPORT Host_ResetQuit( void );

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
