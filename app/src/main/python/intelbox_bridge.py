import builtins, contextlib, getpass, io, logging, os, sys
import importlib


def _use_stdlib_argparse():
    import argparse
    if hasattr(argparse, "MetavarTypeHelpFormatter"):
        return
    saved = sys.path[:]
    sys.path[:] = [p for p in saved if "requirements" not in p]
    del sys.modules["argparse"]
    try:
        importlib.import_module("argparse")
    finally:
        sys.path[:] = saved


_use_stdlib_argparse()

class _W(io.TextIOBase):
    def __init__(self, emit):
        self.emit, self.buf = emit, ""

    def write(self, s):
        self.buf += s
        while "\n" in self.buf:
            line, self.buf = self.buf.split("\n", 1)
            if line.strip():
                self.emit.emit(line.rstrip())
        return len(s)

    def flush(self):
        if self.buf.strip():
            self.emit.emit(self.buf.rstrip())
        self.buf = ""


def _extra(r):
    bits = [str(r[k]) for k in ("emailrecovery", "phoneNumber", "others") if r.get(k)]
    return ("  " + " | ".join(bits)) if bits else ""


def _print_results(results, only_used, emit):
    for r in sorted(results, key=lambda r: r["name"]):
        if r["rateLimit"]:
            if not only_used: emit.emit("[x] " + r["domain"])
        elif r["exists"]:
            emit.emit("[+] " + r["domain"] + _extra(r))
        elif not only_used:
            emit.emit("[-] " + r["domain"])


# holehe: API verified (holehe.core: import_submodules, get_functions(modules, args=None),
# launch_module(module, email, client, out); trio nursery; httpx.AsyncClient).
def holehe(email, only_used, emit):
    import httpx, trio
    from holehe.core import get_functions, import_submodules, launch_module
    websites = get_functions(import_submodules("holehe.modules"))

    async def main():
        out = []
        async with httpx.AsyncClient(timeout=10) as client:
            async with trio.open_nursery() as n:
                for w in websites:
                    n.start_soon(launch_module, w, email, client, out)
        return out

    emit.emit("*" * 8 + " " + email + " " + "*" * 8)
    _print_results(trio.run(main), only_used, emit)
    emit.emit("%d websites checked. [+] used  [-] not used  [x] rate limit" % len(websites))


# ignorant: modules are async f(phone, country_code, client, out); core mirrors holehe (3 sites upstream).
def ignorant(cc, phone, only_used, emit):
    import httpx, trio
    from ignorant.core import get_functions, import_submodules, launch_module
    websites = get_functions(import_submodules("ignorant.modules"))

    async def main():
        out = []
        async with httpx.AsyncClient(timeout=10) as client:
            async with trio.open_nursery() as n:
                for w in websites:
                    n.start_soon(launch_module, w, phone, cc, client, out)
        return out

    emit.emit("*" * 8 + " +%s %s " % (cc, phone) + "*" * 8)
    _print_results(trio.run(main), only_used, emit)


# ---- Intelbox additions (NOT part of sherlock-project) -------------------------------------------------------------
# phone(): offline number analysis with `phonenumbers` (validity, region, carrier, line type, time zones), then the
# original `ignorant` engine for account checks. Accepts "+33 6 12 34 56 78" (country code auto-detected) or a national
# number plus the country-code field.
def phone(q, cc, only_used, emit):
    raw = (q or "").strip()
    cc = (cc or "").strip().lstrip("+")
    digits = "".join(ch for ch in raw if ch.isdigit())
    num = None
    try:
        import phonenumbers
        from phonenumbers import PhoneNumberFormat, PhoneNumberType, carrier, geocoder, timezone
        try:
            if raw.startswith("+") or raw.startswith("00"):
                num = phonenumbers.parse("+" + digits.removeprefix("00") if raw.startswith("00") else raw, None)
            elif cc.isdigit():
                region = phonenumbers.region_code_for_country_code(int(cc))
                num = phonenumbers.parse(digits, region)
        except Exception as ex:
            emit.emit("[!] could not parse number: %s" % ex)
        if num is not None:
            kinds = {v: k for k, v in vars(PhoneNumberType).items() if k.isupper() and isinstance(v, int)}
            emit.emit("[i] E.164: " + phonenumbers.format_number(num, PhoneNumberFormat.E164))
            emit.emit("[i] valid: %s | possible: %s" % (phonenumbers.is_valid_number(num), phonenumbers.is_possible_number(num)))
            emit.emit("[i] region: %s (%s)" % (phonenumbers.region_code_for_number(num), geocoder.description_for_number(num, "en") or "n/a"))
            emit.emit("[i] carrier (original allocation, not live/ported): %s" % (carrier.name_for_number(num, "en") or "n/a"))
            emit.emit("[i] line type: %s" % kinds.get(phonenumbers.number_type(num), "UNKNOWN"))
            emit.emit("[i] time zones: %s" % ", ".join(timezone.time_zones_for_number(num)))
            cc, digits = str(num.country_code), str(num.national_number)
    except ImportError:
        emit.emit("[!] phonenumbers not installed; skipping offline analysis")
    if not cc or not digits:
        emit.emit("[!] need a number starting with + (e.g. +33612345678) or a country code in the second field")
        return
    ignorant(cc, digits, only_used, emit)


# selftest(): reports which GHunt / engine dependencies import on this device (native wheels are the usual failure).
def selftest(emit):
    import importlib
    mods = ["numpy", "scipy", "PIL", "pywt", "imagehash", "geopy", "httpx", "h2", "rich", "bs4", "beautifultable",
            "alive_progress", "google.protobuf", "autoslot", "humanize", "inflection", "jsonpickle", "packaging",
            "rich_argparse", "dns", "dateutil", "trio", "phonenumbers",
            "ghunt", "sherlock_project", "holehe", "ignorant", "crosslinked"]
    bad = 0
    for m in mods:
        try:
            importlib.import_module(m)
            emit.emit("[+] " + m)
        except Exception as ex:
            bad += 1
            emit.emit("[-] %s: %r" % (m, ex))
    try:
        from importlib.metadata import version
        emit.emit("[+] importlib.metadata sees ghunt %s" % version("ghunt"))
    except Exception as ex:
        bad += 1
        emit.emit("[-] importlib.metadata cannot see ghunt (GHunt reads its own version at start-up): %r" % ex)
    try:
        import ghunt.ghunt as g
        emit.emit("[+] ghunt.ghunt.main %s" % ("found" if callable(getattr(g, "main", None)) else "MISSING"))
    except Exception as ex:
        bad += 1
        emit.emit("[-] ghunt.ghunt import: %r" % ex)
    emit.emit("%d/%d modules import OK" % (len(mods) - bad, len(mods)))


# sherlock-project: sherlock(username, site_data, query_notify, ...) where site_data = {name: site.information}
# (same glue the upstream main() uses). sherlock() itself calls query_notify.start(username).
def sherlock(username, nsfw, only, emit):
    from sherlock_project.notify import QueryNotify
    from sherlock_project.result import QueryStatus
    from sherlock_project.sherlock import sherlock as run
    from sherlock_project.sites import SitesInformation

    class N(QueryNotify):
        def start(self, message=None):
            emit.emit("[*] Checking username %s on:" % message)

        def update(self, result):
            if result.status == QueryStatus.CLAIMED:
                emit.emit("[+] %s: %s" % (result.site_name, result.site_url_user))

        def finish(self, message=None):
            pass

    sites = SitesInformation()
    if not nsfw:
        sites.remove_nsfw_sites()
    data = {s.name: s.information for s in sites}
    if only.strip():
        want = [x.strip().lower() for x in only.replace(",", " ").split()]
        data = {k: v for k, v in data.items() if k.lower() in want}
    for u in username.replace(",", " ").split():
        res = run(u, data, N())
        emit.emit("[*] Search completed with %d results" % sum(1 for v in res.values() if v["status"].status == QueryStatus.CLAIMED))


def _run_cli(script, modules, argv, emit, answers=None, entry=None):
    """Run an installed package's own CLI (console_scripts entry point, else runpy)."""
    w = _W(emit)
    old_argv, old_input, old_gp = sys.argv, builtins.input, getpass.getpass
    if answers is not None:
        it = iter(answers)

        def fake(prompt=""):
            emit.emit(str(prompt).rstrip())
            return next(it, "")
        builtins.input = fake
        getpass.getpass = fake
    with contextlib.redirect_stdout(w), contextlib.redirect_stderr(w):
        logging.basicConfig(stream=w, level=logging.INFO, force=True)
        sys.argv = [script] + list(argv)
        try:
            fn = None
            if entry:
                try:
                    import importlib
                    mod, _, name = entry.partition(":")
                    fn = getattr(importlib.import_module(mod), name)
                except Exception as ex:
                    emit.emit("[!] explicit entry %s failed (%r); trying fallbacks" % (entry, ex))
            try:
                from importlib.metadata import entry_points
                for e in ([] if fn else entry_points(group="console_scripts")):
                    if e.name == script:
                        fn = e.load()
                        break
            except Exception:
                pass
            if fn:
                fn()
            else:
                import runpy
                err = None
                for m in modules:
                    try:
                        runpy.run_module(m, run_name="__main__")
                        err = None
                        break
                    except ImportError as ex:
                        err = ex
                if err:
                    emit.emit("[!] could not locate CLI entry point for %s: %r" % (script, err))
        except SystemExit:
            pass
        except Exception as e:
            emit.emit("[!] " + repr(e))
        finally:
            sys.argv, builtins.input, getpass.getpass = old_argv, old_input, old_gp
    w.flush()


# GHunt: README documents `ghunt login` menu: [1] listener, [2] paste base64-encoded cookies, [3] manual cookies;
# subcommands: login, email, gaia, drive, geolocate, spiderdal; --json FILE on email/gaia/drive.
def _ghunt_env(home):
    os.environ["HOME"] = home
    os.makedirs(os.path.join(home, ".malfrats", "ghunt"), exist_ok=True)   # GHunt keeps creds/config here
    try:                                                                    # httpx uses certifi; make sure a CA file resolves
        import certifi
        os.environ.setdefault("SSL_CERT_FILE", certifi.where())
    except Exception:
        pass


def ghunt_login(b64, home, emit):
    _ghunt_env(home)
    _run_cli("ghunt", ["ghunt.ghunt", "ghunt"], ["login"], emit, answers=["2", b64.strip()], entry="ghunt.ghunt:main")


def ghunt(cmd, target, json_out, home, emit):
    _ghunt_env(home)
    argv = [cmd] + target.split()
    path = os.path.join(home, "ghunt_result.json")
    if json_out and cmd in ("email", "gaia", "drive"):
        if os.path.exists(path):
            os.remove(path)
        argv += ["--json", path]
    _run_cli("ghunt", ["ghunt.ghunt", "ghunt"], argv, emit, entry="ghunt.ghunt:main")
    if json_out and os.path.exists(path):
        emit.emit(open(path).read())


# CrossLinked: README args: company_name, -f NFORMAT, -t TIMEOUT, -j JITTER, --search ENGINE, -o OUTFILE,
# --proxy, --proxy-file. Writes names.txt / names.csv into the working directory.
def crosslinked(company, fmt, engines, timeout, jitter, home, emit):
    d = os.path.join(home, "crosslinked")
    os.makedirs(d, exist_ok=True)
    os.chdir(d)
    _run_cli("crosslinked", ["crosslinked"], ["-f", fmt, "-t", str(timeout), "-j", str(jitter), "--search", engines, company], emit)
    p = os.path.join(d, "names.txt")
    if os.path.exists(p):
        emit.emit("---- names.txt ----")
        for line in open(p).read().splitlines():
            emit.emit(line)
