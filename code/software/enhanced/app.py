"""Grazioso Salvare rescue dashboard (standalone Dash app).

"""
import base64
import os

import dash_leaflet as dl
import pandas as pd
import plotly.express as px
from dash import Dash, Input, Output, State, ctx, dash_table, dcc, html, no_update
from dotenv import load_dotenv

import auth
from CRUD_Python_Module import AnimalShelter
from validation import ANIMAL_TYPES, SEX_VALUES, ValidationError

load_dotenv()

TITLE = "Rebekah Frank Dashboard"
LOGO_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets", "Grazioso Salvare Logo.png")

COLUMNS = ["rec_num", "age_upon_outcome", "animal_id", "animal_type", "breed", "color",
           "date_of_birth", "datetime", "monthyear", "name", "outcome_subtype",
           "outcome_type", "sex_upon_outcome", "location_lat", "location_long",
           "age_upon_outcome_in_weeks"]

# The three rescue filters (same breeds as the original dashboard)
RESCUE_QUERIES = {
    "ALL": {},
    "WATER": {"animal_type": "Dog",
              "breed": {"$regex": "Labrador Retriever|Newfoundland|Chesapeake"}},
    "MOUNTAIN": {"animal_type": "Dog",
                 "breed": {"$regex": "German Shepherd|Alaskan Malamute|Old English Sheepdog|Siberian Husky"}},
    "DISASTER": {"animal_type": "Dog",
                 "breed": {"$regex": "Bloodhound|Bluetick Coonhound|Black and Tan Coonhound"}},
}

# Labels displayed beside the animal information fields.
FORM_FIELDS = {
    "animal_id": "Animal ID", "animal_type": "Type", "breed": "Breed", "color": "Color",
    "name": "Name", "sex_upon_outcome": "Sex", "age_upon_outcome_in_weeks": "Age (weeks)",
    "location_lat": "Latitude", "location_long": "Longitude",
}
HIDDEN = {"display": "none"}
SHOWN = {"display": "block"}
INLINE = {"display": "inline-block"}


def load_logo():
    """Return the logo image, or None if the file isn't there."""
    if not os.path.isfile(LOGO_FILE):
        return None
    with open(LOGO_FILE, "rb") as f:
        encoded = base64.b64encode(f.read()).decode()
    return html.Center(html.Img(src="data:image/png;base64," + encoded, width="200"))


def selected_row(view_data, selected_rows):
    """get the selected animal from the dashboard table."""
    if not view_data or not selected_rows:
        return None
    index = selected_rows[0]
    if 0 <= index < len(view_data):
        return view_data[index]
    return None


def form_box(field):
    if field == "animal_type":
        box = dcc.Dropdown(id="form-" + field, options=ANIMAL_TYPES)
    elif field == "sex_upon_outcome":
        box = dcc.Dropdown(id="form-" + field, options=SEX_VALUES)
    else:
        box = dcc.Input(id="form-" + field, type="text", style={"width": "100%"})
    return html.Div([html.Label(FORM_FIELDS[field]), box], style={"minWidth": "180px", "flex": "1"})


def make_layout():
    logo = load_logo()
    return html.Div([
        dcc.Store(id="auth-token", storage_type="session"),
        dcc.Store(id="data-version", data=0),
        dcc.ConfirmDialog(id="confirm-delete"),
        *([logo] if logo else []),
        html.Center(html.H3(TITLE)),
        html.Div([
            html.Span(id="role-label", style={"marginRight": "16px", "fontWeight": "bold"}),
            html.Div(id="login-panel", style=INLINE, children=[
                dcc.Input(id="admin-password", type="password", placeholder="Admin password"),
                html.Button("Log in", id="login-button", n_clicks=0),
                html.Span(id="login-message", style={"marginLeft": "12px", "color": "#b00020"}),
            ]),
            html.Button("Log out", id="logout-button", n_clicks=0, style=HIDDEN),
        ], style={"textAlign": "right"}),
        html.Hr(),
        dcc.RadioItems(
            id="filter-type",
            options=[{"label": "All Animals", "value": "ALL"},
                     {"label": "Water Rescue", "value": "WATER"},
                     {"label": "Mountain/Wilderness Rescue", "value": "MOUNTAIN"},
                     {"label": "Disaster/Tracking", "value": "DISASTER"}],
            value="ALL",
            labelStyle={"display": "inline-block", "margin-right": "15px"},
        ),
        dash_table.DataTable(
            id="datatable-id",
            columns=[{"name": c, "id": c} for c in COLUMNS],
            data=[],
            page_size=10,
            sort_action="native",
            filter_action="native",
            row_selectable="single",
            selected_rows=[0],
            style_table={"overflowX": "auto"},
            style_cell={"textAlign": "left"},
        ),
        html.Br(),
        html.Div(id="admin-panel", style=HIDDEN, children=[
            html.H4("Admin panel"),
            html.P("Pick a row to edit or delete it, or fill in the boxes and press Add."),
            html.Div([form_box(f) for f in FORM_FIELDS],
                     style={"display": "flex", "flexWrap": "wrap", "gap": "12px"}),
            html.Div([
                html.Button("Add", id="add-button", n_clicks=0),
                html.Button("Update selected", id="update-button", n_clicks=0),
                html.Button("Delete selected", id="delete-button", n_clicks=0),
            ], style={"marginTop": "12px", "display": "flex", "gap": "8px"}),
        ]),
        html.Div(id="admin-message", style={"marginTop": "8px", "fontWeight": "bold"}),
        html.Hr(),
        # chart and map side by side
        html.Div(style={"display": "flex"}, children=[
            html.Div(id="graph-id"),
            html.Div(id="map-id"),
        ]),
    ])


def make_app(db):
    app = Dash(__name__, title=TITLE)
    app.layout = make_layout

    # table: reload when the filter changes or after an add/update/delete
    @app.callback(Output("datatable-id", "data"),
                  Input("filter-type", "value"), Input("data-version", "data"))
    def update_table(filter_type, _version):
        return db.read(RESCUE_QUERIES.get(filter_type, {}))

    # pie chart of the top 10 breeds in the rows showing
    @app.callback(Output("graph-id", "children"),
                  Input("datatable-id", "derived_virtual_data"))
    def update_graph(view_data):
        if not view_data:
            return html.P("No data to chart.")
        df = pd.DataFrame(view_data)
        if "breed" not in df.columns:
            return html.P("No data to chart.")
        counts = df["breed"].value_counts().nlargest(10)
        return dcc.Graph(figure=px.pie(values=counts.values, names=counts.index,
                                       title="Top 10 Breeds Distribution"))

    # map of the selected animal (columns are read by name now, not by number)
    @app.callback(Output("map-id", "children"),
                  Input("datatable-id", "derived_virtual_data"),
                  Input("datatable-id", "derived_virtual_selected_rows"))
    def update_map(view_data, selected_rows):
        row = selected_row(view_data, selected_rows)
        try:
            lat = float(row["location_lat"])
            lon = float(row["location_long"])
        except (TypeError, KeyError, ValueError):
            return html.P("Select an animal with a location to see it on the map.")
        return dl.Map(style={"width": "1000px", "height": "500px"}, center=[lat, lon], zoom=10, children=[
            dl.TileLayer(),
            dl.Marker(position=[lat, lon], children=[
                dl.Tooltip(str(row.get("breed", ""))),
                dl.Popup([html.H4("Animal Name"), html.P(str(row.get("name") or "Unnamed"))]),
            ]),
        ])

    # picking a row copies its values into the admin form
    @app.callback(*[Output("form-" + f, "value") for f in FORM_FIELDS],
                  Input("datatable-id", "derived_virtual_selected_rows"),
                  State("datatable-id", "derived_virtual_data"))
    def fill_form(selected_rows, view_data):
        row = selected_row(view_data, selected_rows) or {}
        return [("" if row.get(f) is None else str(row.get(f))) for f in FORM_FIELDS]

    @app.callback(Output("auth-token", "data"), Output("login-message", "children"),
                  Output("admin-password", "value"),
                  Input("login-button", "n_clicks"), Input("logout-button", "n_clicks"),
                  State("admin-password", "value"), State("auth-token", "data"),
                  prevent_initial_call=True)
    def login_or_logout(_login, _logout, password, token):
        if ctx.triggered_id == "logout-button":
            return None, "", ""
        new_token = auth.login(password)
        if new_token:
            return new_token, "", ""
        return token, "Invalid password", ""

    # show the admin panel only while the token is a valid admin token
    @app.callback(Output("admin-panel", "style"), Output("login-panel", "style"),
                  Output("logout-button", "style"), Output("role-label", "children"),
                  Input("auth-token", "data"))
    def show_role(token):
        if auth.is_admin(token):
            return SHOWN, HIDDEN, INLINE, "Role: admin"
        return HIDDEN, INLINE, HIDDEN, "Role: viewer (read-only)"

    # Delete button only opens the "are you sure?" box
    @app.callback(Output("confirm-delete", "displayed"), Output("confirm-delete", "message"),
                  Output("admin-message", "children", allow_duplicate=True),
                  Input("delete-button", "n_clicks"),
                  State("auth-token", "data"), State("datatable-id", "derived_virtual_data"),
                  State("datatable-id", "derived_virtual_selected_rows"),
                  prevent_initial_call=True)
    def ask_to_delete(_clicks, token, view_data, selected_rows):
        if not auth.is_admin(token):
            return False, "", "Please log in as admin first."
        row = selected_row(view_data, selected_rows)
        if row is None or row.get("rec_num") is None:
            return False, "", "Pick an animal in the table first."
        return True, f"Delete {row.get('animal_id', 'this animal')}? This can't be undone.", ""

    # add / update / confirmed delete all end up here
    @app.callback(Output("admin-message", "children"), Output("data-version", "data"),
                  Input("add-button", "n_clicks"), Input("update-button", "n_clicks"),
                  Input("confirm-delete", "submit_n_clicks"),
                  State("auth-token", "data"),
                  *[State("form-" + f, "value") for f in FORM_FIELDS],
                  State("datatable-id", "derived_virtual_data"),
                  State("datatable-id", "derived_virtual_selected_rows"),
                  State("data-version", "data"),
                  prevent_initial_call=True)
    def admin_action(_add, _update, _confirm, token, *rest):
        values = rest[:len(FORM_FIELDS)]
        view_data, selected_rows, version = rest[len(FORM_FIELDS):]
        form = {f: ("" if v is None else v) for f, v in zip(FORM_FIELDS, values)}
        button = ctx.triggered_id

        # check admin access before allowing database changes.
        if not auth.is_admin(token):
            return "Please log in as admin first.", no_update

        row = selected_row(view_data, selected_rows)
        rec_num = None if row is None else row.get("rec_num")
        if button in ("update-button", "confirm-delete"):
            if rec_num is None:
                return "Pick an animal in the table first.", no_update
            rec_num = int(rec_num)

        try:
            if button == "add-button":
                if db.create(form) is None:
                    return "Could not save the animal. Nothing was changed.", no_update
                message = "Animal added."
            elif button == "update-button":
                update_values = {
                    field: value for field, value in form.items()
                    if value not in ("", None)
                }
                if not update_values:
                    return "Enter at least one field to update.", no_update
                if db.update({"rec_num": rec_num}, update_values) == 0:
                    return "No changes were made.", no_update
                message = "Animal updated."
            elif button == "confirm-delete":
                if db.delete({"rec_num": rec_num}) == 0:
                    return "Nothing was deleted.", no_update
                message = "Animal deleted."
            else:
                return no_update, no_update
        except ValidationError as err:
            return f"Not saved: {err}.", no_update
        return message, (version or 0) + 1

    return app


if __name__ == "__main__":
    app = make_app(AnimalShelter())
    app.run(debug=False)
