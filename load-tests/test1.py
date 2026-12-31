import time
from collections import Counter

import gevent
from gevent.event import Event
from locust import constant, events, task
from locust.exception import StopUser

from buyer import ParkingBuyer

everyone_ready = Event()
results = Counter()
state = {"next": 0, "prepared": 0, "finished": 0, "started_at": None}


@events.test_start.add_listener
def reset(environment, **_):
    everyone_ready.clear()
    results.clear()
    state.update(next=0, prepared=0, finished=0, started_at=None)


class SimultaneousBuyer(ParkingBuyer):
    wait_time = constant(0)

    def on_start(self):
        state["next"] += 1
        self.signed_in = self.prepare(state["next"])
        state["prepared"] += 1
        if state["prepared"] == total(self.environment):
            print(f"\nSvih {state['prepared']} kupaca je prijavljeno. Kupovina počinje.\n", flush=True)
            state["started_at"] = time.time()
            everyone_ready.set()
        elif state["prepared"] % 100 == 0:
            print(f"Prijavljeno kupaca: {state['prepared']}", flush=True)

    @task
    def buy_once(self):
        everyone_ready.wait()
        try:
            result = self.buy() if self.signed_in else "GREŠKA: prijava"
        except Exception as error:
            result = f"GREŠKA: {type(error).__name__}"
        results[result] += 1
        state["finished"] += 1
        if state["finished"] == total(self.environment):
            gevent.spawn_later(1, finish, self.environment)
        raise StopUser()


def total(environment):
    return environment.runner.target_user_count


def finish(environment):
    print(f"\n=== TEST 1: {state['finished']} kupaca, trajalo {time.time() - state['started_at']:.0f} s ===")
    for result, count in results.most_common():
        print(f"{count:6}  {result}")
    print("", flush=True)
    if environment.parsed_options.headless:
        environment.runner.quit()
    else:
        environment.runner.stop()
