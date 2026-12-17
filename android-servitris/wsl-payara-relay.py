#!/usr/bin/env python3
"""Forward Waydroid API traffic from its WSL bridge to Windows-hosted Payara."""

import argparse
import select
import socket
import socketserver
import subprocess
import sys


def default_gateway():
    result = subprocess.run(
        ["ip", "route", "show", "default"],
        check=True,
        capture_output=True,
        text=True,
    )
    for route in result.stdout.splitlines():
        fields = route.split()
        if "via" in fields:
            return fields[fields.index("via") + 1]
    raise RuntimeError("WSL:s standard-gateway kunde inte hittas.")


class RelayHandler(socketserver.BaseRequestHandler):
    def handle(self):
        upstream = None
        try:
            upstream = socket.create_connection(
                (self.server.upstream_address, self.server.upstream_port), timeout=10
            )
            client = self.request
            client.settimeout(120)
            upstream.settimeout(120)
            pairs = [(client, upstream), (upstream, client)]

            while pairs:
                readable, _, _ = select.select([source for source, _ in pairs], [], [], 120)
                if not readable:
                    break
                for source in readable:
                    pair = next(pair for pair in pairs if pair[0] is source)
                    destination = pair[1]
                    data = source.recv(65536)
                    if data:
                        destination.sendall(data)
                    else:
                        pairs.remove(pair)
                        try:
                            destination.shutdown(socket.SHUT_WR)
                        except OSError:
                            pass
        except (OSError, TimeoutError) as error:
            print("Relayfel från {}: {}".format(self.client_address[0], error), flush=True)
        finally:
            if upstream is not None:
                upstream.close()
            self.request.close()


class ThreadedRelay(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--listen-address", default="192.168.240.1")
    parser.add_argument("--listen-port", type=int, default=8080)
    parser.add_argument("--upstream-address", default=None)
    parser.add_argument("--upstream-port", type=int, default=8080)
    args = parser.parse_args()

    try:
        upstream = args.upstream_address or default_gateway()
        server = ThreadedRelay((args.listen_address, args.listen_port), RelayHandler)
    except (OSError, RuntimeError, subprocess.SubprocessError) as error:
        parser.error(str(error))

    server.upstream_address = upstream
    server.upstream_port = args.upstream_port
    print(
        "Payara-relay lyssnar på {}:{} och vidarebefordrar till {}:{}".format(
            args.listen_address, args.listen_port, upstream, args.upstream_port
        ),
        flush=True,
    )
    try:
        server.serve_forever(poll_interval=0.25)
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
