"""Typed MCP inputs. Keep unrecognized extension fields intact for gateway adapters."""
from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, create_model

READ = {
    "pigmee.list", "pigmee.status", "pigmee.receipt", "pigmee.observe", "pigmee.inspect",
    "pigmee.hazards", "pigmee.menu", "pigmee.task_status", "pigmee.ui_inspect", "recipes.query",
    "recipes.inspect", "ae2.inventory", "ae2.pattern_providers", "ae2.task_status",
    "configuration.describe", "machine.describe",
}
NO_SESSION = {
    "pigmee.list", "pigmee.status", "pigmee.receipt", "pigmee.new_window", "pigmee.acquire",
    "pigmee.observe", "pigmee.inspect", "pigmee.hazards", "pigmee.task_status", "pigmee.ui_inspect",
    "recipes.query", "recipes.inspect", "ae2.task_status", "ae2.forget_task",
}
ID = Annotated[str, Field(min_length=1, max_length=256)]
OFFSET = Annotated[int, Field(ge=0)]
POSITION = dict(dimension=ID, x=int, y=int, z=int)
MENU = dict(menu_id=ID, window=int, revision=int)
AIM = dict(yaw=Annotated[float, Field(ge=-360, le=360)], pitch=Annotated[float, Field(ge=-90, le=90)])
REQUIRED = {
    "pigmee.receipt": dict(original_request_id=ID),
    "pigmee.transfer_control": dict(previous_controller_id=ID),
    "pigmee.select_slot": dict(slot=Annotated[int, Field(ge=0, le=8)]),
    "pigmee.input": dict(**AIM, flags=Annotated[int, Field(ge=0, le=127, description="1 forward, 2 back, 4 left, 8 right, 16 jump, 32 sneak, 64 sprint")]),
    "pigmee.move_to": POSITION,
    "pigmee.inspect": dict(dimension=ID, kind=Literal["block", "entity", "ae2_part"]),
    "pigmee.place": dict(**POSITION, face=ID),
    "pigmee.interact_entity": dict(dimension=ID, entity_id=ID),
    "pigmee.wait": dict(ticks=Annotated[int, Field(ge=1, le=1200)]),
    "pigmee.menu_click": dict(**MENU, slot=int, button=Literal[0, 1]),
    "pigmee.transfer": dict(**MENU, source_slot=int, destination_slot=int, amount=Annotated[int, Field(ge=1, le=64)]),
    "pigmee.ui_action": dict(client_id=ID, menu_id=ID, revision=int, layout_revision=int, kind=Literal["click", "drag", "input", "button", "key"]),
    "recipes.inspect": dict(recipe_id=ID),
    "machine.describe": POSITION,
    "machine.configure": dict(**POSITION, expected_facing=ID, resource=ID, side=ID, expected_value=ID, value=ID),
    "ae2.transfer": dict(direction=Literal["deposit", "withdraw"], slot=int, amount=int),
    "ae2.craft_manual": dict(recipe_id=ID),
    "ae2.plan_craft": dict(key_id=ID, amount=int),
    "ae2.encode_pattern": dict(mode=Literal["CRAFTING", "PROCESSING"], inputs=list[dict]),
    "ae2.install_pattern": dict(provider_slot=int),
    "ae2.remove_pattern": dict(provider_slot=int),
}
OPTIONAL = {
    "pigmee.list": dict(offset=OFFSET, limit=Annotated[int, Field(ge=1, le=16)], summary=bool,
                        state=Literal["ACTIVE", "DORMANT", "CARRIED", "DEAD", "QUARANTINED"]),
    "pigmee.ui_inspect": dict(screenshot=bool),
    "pigmee.ui_action": dict(slot=int, slots=list[int], x=int, y=int, button=int | str, text=str, key=str, click_type=str),
    "pigmee.observe": dict(offset=OFFSET, entity_offset=OFFSET, radius=Annotated[int, Field(ge=1, le=8)]),
    "pigmee.inspect": dict(x=int, y=int, z=int, entity_id=ID, face=str),
    "pigmee.menu": dict(offset=OFFSET),
    "pigmee.interact": dict(**POSITION, **AIM, action=Literal[1, 2, 3, 4, 5, 6, 9, 10, 11], kind=str, face=str, part_face=str, entity_id=ID),
    "pigmee.break": dict(**POSITION, face=str, mode=str, budget_ticks=int),
    "pigmee.use_item": dict(hand=str, mode=Literal["start", "release"], budget_ticks=int),
    "pigmee.interact_entity": dict(hand=str, mode=Literal["use", "attack"]),
    "recipes.query": dict(filter=str, offset=OFFSET),
    "ae2.inventory": dict(filter=str, offset=OFFSET),
    "ae2.pattern_providers": dict(offset=OFFSET),
    "ae2.encode_pattern": dict(outputs=list[dict], recipe_id=str, expected_recipe_hash=str),
    "ae2.transfer": dict(key_id=str),
    "configuration.describe": dict(**POSITION, adapter_id=str),
    "configuration.apply": dict(**POSITION, adapter_id=str, pack=dict),
    "pigmee.configure": dict(**POSITION, adapter_id=str, pack=dict),
}


def request_model(operation: str) -> type[BaseModel]:
    required = dict(REQUIRED.get(operation, {}))
    optional = dict(world_id=ID, **OPTIONAL.get(operation, {}))
    if operation not in {"pigmee.list", "pigmee.receipt", "pigmee.new_window"}:
        fields = optional if operation in {"pigmee.task_status", "pigmee.cancel", "ae2.cancel", "pigmee.release"} else required
        fields["actor_id"] = ID
    if operation not in READ and operation != "pigmee.ui_action":
        required["server_id"] = ID
    if operation not in READ and operation != "pigmee.new_window":
        required["request_id"] = ID
    if operation not in NO_SESSION:
        required["session_id"] = ID
        if operation != "pigmee.ui_action":
            required["generation"] = ID
    if operation.endswith((".cancel", ".task_status")) or operation in {"ae2.craft", "ae2.forget_task"}:
        required["task_id"] = ID
    if operation in {"pigmee.acquire", "pigmee.transfer_control"}:
        optional["auto_renew_seconds"] = Annotated[int, Field(ge=0, le=600, description="Opt in to bounded MCP renewal, default off")]
    if operation == "pigmee.heartbeat":
        optional["request_id"] = required.pop("request_id")
        optional["sequence"] = Annotated[int, Field(ge=1, le=2147483647)]
    return create_model(operation.replace(".", "_") + "_request", __config__=ConfigDict(extra="allow", strict=True),
                        **{key: (kind, ...) for key, kind in required.items()},
                        **{key: (kind, None) for key, kind in optional.items()})
