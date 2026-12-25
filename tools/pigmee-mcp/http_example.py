"""Read authorized actors, or run a five-tick wait on an explicitly selected actor."""
import argparse
import getpass
from http.client import HTTPConnection
import json
import os
import time
from uuid import UUID, uuid4


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--actor", type=UUID, help="opt in to acquiring, waiting and releasing this actor")
    args = parser.parse_args()
    token = os.getenv("PIGMEE_GATEWAY_TOKEN") or getpass.getpass("Gateway token: ")
    if not 32 <= len(token) <= 256 or not all("!" <= c <= "~" for c in token):
        raise SystemExit("Invalid gateway token format.")
    headers = {"Authorization": "Bearer " + token, "Content-Type": "application/json"}

    def call(method, path, body=None):
        connection = HTTPConnection("127.0.0.1", args.port, timeout=7)
        try:
            connection.request(method, "/api/v1/" + path, None if body is None else json.dumps(body), headers)
            response = connection.getresponse()
            if response.status not in (200, 202):
                raise RuntimeError(f"HTTP {response.status}")
            data = json.loads(response.read())
            if data["status"] not in {"COMPLETED", "ACCEPTED", "RUNNING"}:
                raise RuntimeError(data["status"])
            return data
        finally:
            connection.close()

    caps = call("GET", "capabilities")
    world = str(UUID(caps["world_id"]))
    if not args.actor:
        offset = 0
        while True:
            page = call("GET", f"actors?summary=true&world_id={world}&offset={offset}")
            for actor in page["actors"]:
                print(actor["actor_id"], actor["state"], actor["name"])
            if "next_offset" not in page:
                print("Total", page["total"])
                return
            offset = page["next_offset"]

    required = {"pigmee.status", "pigmee.acquire", "pigmee.wait", "pigmee.task_status", "pigmee.release", "pigmee.receipt"}
    if missing := required.difference(caps["supported_operations"]):
        raise SystemExit(f"Missing permissions: {sorted(missing)}")
    path = f"actors/{args.actor}"
    state = call("GET", f"{path}?world_id={world}")
    if state["control"] != "IDLE" or state["state"] not in {"ACTIVE", "DORMANT"}:
        raise SystemExit("Choose an idle active or dormant actor.")

    def submit(method, route, **fields):
        rid = str(uuid4())
        print(method, route, "request_id", rid, flush=True)
        body = dict(world_id=world, server_id=caps["server_id"], request_id=rid, **fields)
        try:
            return call(method, route, body)
        except (OSError, RuntimeError) as error:
            if isinstance(error, RuntimeError) and str(error) not in {"HTTP 504", "RESPONSE_UNKNOWN"}:
                raise
            return call("GET", f"requests/{rid}?world_id={world}&server_id={caps['server_id']}")

    lease = submit("POST", path + "/sessions")
    session = str(UUID(lease["session_id"]))
    try:
        task = submit("POST", path + "/commands", operation="pigmee.wait", ticks=5,
                      session_id=session, generation=lease["generation"])
        task_id = UUID(task["task_id"])
        for _ in range(30):
            result = call("GET", f"tasks/{task_id}?world_id={world}")
            if result["status"] == "COMPLETED":
                print("Wait completed", task_id)
                return
            time.sleep(.1)
        raise TimeoutError("Wait task did not finish.")
    finally:
        submit("DELETE", f"sessions/{session}")


if __name__ == "__main__":
    main()
