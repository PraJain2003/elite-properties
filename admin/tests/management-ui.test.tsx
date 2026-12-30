import { afterEach, expect, it, vi } from "vitest";
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { createMemoryRouter, RouterProvider } from "react-router-dom";
import { api, ApiError } from "../src/lib/api";
import { LeadDetail } from "../src/features/leads/leads";
afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});
function mount(element: React.ReactNode, path: string, entry: string) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  const router = createMemoryRouter([{ path, element }], {
    initialEntries: [entry],
  });
  render(
    <QueryClientProvider client={client}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );
  return client;
}
it("preserves an inquiry draft and its original version across background refresh and 409", async () => {
  const lead = {
    _id: "112345678901234567890123",
    name: "Demo contact",
    email: "demo@example.test",
    message: "Demo inquiry",
    status: "new",
    adminNote: "Original",
    version: 2,
    createdAt: "2026-11-04T00:00:00Z",
  };
  const request = vi
    .spyOn(api, "request")
    .mockImplementation(async (_path, options) => {
      if (options?.method === "PUT") throw new ApiError(409, "Inquiry changed");
      return { lead };
    });
  const user = userEvent.setup();
  const client = mount(<LeadDetail />, "/leads/:id", `/leads/${lead._id}`);
  const note = await screen.findByLabelText("Internal note");
  await user.clear(note);
  await user.type(note, "My draft");
  act(() =>
    client.setQueryData(["leads", "detail", lead._id], {
      lead: { ...lead, version: 3, adminNote: "Other change" },
    }),
  );
  await user.click(screen.getByRole("button", { name: "Save resolution" }));
  await screen.findByText(/Inquiry changed Refresh and review/);
  const call = request.mock.calls.find(
    ([, options]) => options?.method === "PUT",
  )!;
  expect(JSON.parse(String(call[1]?.body))).toMatchObject({
    expectedVersion: 2,
    adminNote: "My draft",
  });
  expect(
    (screen.getByLabelText("Internal note") as HTMLTextAreaElement).value,
  ).toBe("My draft");
});
