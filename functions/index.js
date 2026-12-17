const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { logger } = require("firebase-functions");

initializeApp();

exports.notifyPropertyOwnerOfContactRequest = onDocumentWritten(
  "contact_requests/{requestId}",
  async (event) => {
    const before = event.data.before.exists ? event.data.before.data() : null;
    const request = event.data.after.exists ? event.data.after.data() : null;
    if (!request || request.status !== "pending" || (before && before.status === "pending")
        || !request.propertyOwnerId) return;

    const db = getFirestore();
    const ownerRef = db.collection("users").doc(request.propertyOwnerId);
    const owner = await ownerRef.get();
    const tokens = owner.get("fcmTokens");
    if (!Array.isArray(tokens) || tokens.length === 0) {
      logger.info("No registered notification devices for property owner", {
        ownerId: request.propertyOwnerId,
      });
      return;
    }

    const result = await getMessaging().sendEachForMulticast({
      tokens,
      data: {
        type: "property_contact_request",
        title: "New property contact request",
        body: `${request.explorerName || "An explorer"} wants to contact you about ${request.propertyTitle || "your property"}.`,
        propertyId: String(request.propertyId || ""),
        requestId: event.params.requestId,
      },
      android: { priority: "high" },
    });

    const invalidTokens = [];
    result.responses.forEach((response, index) => {
      if (!response.success && response.error
          && ["messaging/invalid-registration-token", "messaging/registration-token-not-registered"]
            .includes(response.error.code)) {
        invalidTokens.push(tokens[index]);
      }
    });
    if (invalidTokens.length) {
      await ownerRef.update({ fcmTokens: FieldValue.arrayRemove(...invalidTokens) });
    }
  }
);
