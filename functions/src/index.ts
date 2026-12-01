import * as functions from "firebase-functions";
import * as admin from "firebase-admin";
import * as crypto from "crypto";
import { PDFDocument, rgb, StandardFonts } from "pdf-lib";

admin.initializeApp();
const db = admin.firestore();

function isMemberAuth(agData: FirebaseFirestore.DocumentData, auth: NonNullable<functions.https.CallableContext["auth"]>): boolean {
  const uid = auth.uid;
  const email = auth.token.email_verified === true && typeof auth.token.email === "string"
    ? auth.token.email.toLowerCase()
    : "";
  const phone = typeof auth.token.phone_number === "string" ? auth.token.phone_number : "";
  const participantUids: string[] = Array.isArray(agData.participantUids) ? agData.participantUids : [];
  const participantEmails: string[] = Array.isArray(agData.participantEmails) ? agData.participantEmails : [];
  const participantPhones: string[] = Array.isArray(agData.participantPhones) ? agData.participantPhones : [];

  return agData.ownerId === uid ||
    participantUids.includes(uid) ||
    (email.length > 0 && participantEmails.includes(email)) ||
    (phone.length > 0 && participantPhones.includes(phone));
}

function timingSafeHexEquals(a: string, b: string): boolean {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length === 0 || a.length !== b.length || a.length % 2 !== 0) return false;
  try {
    const bufA = Buffer.from(a, "hex");
    const bufB = Buffer.from(b, "hex");
    if (bufA.length !== bufB.length || bufA.length === 0) return false;
    return crypto.timingSafeEqual(bufA, bufB);
  } catch {
    return false;
  }
}

function assertValidDocId(value: unknown, label: string): string {
  if (typeof value !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(value)) {
    throw new functions.https.HttpsError("invalid-argument", `${label} غير صالح.`);
  }
  return value;
}

// 1. sendOtp Cloud Function
export const sendOtp = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول لاستلام رمز التحقق.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");
  const targetIdentifier = typeof data?.targetIdentifier === "string" ? data.targetIdentifier.trim() : "";
  if (!targetIdentifier || targetIdentifier.length > 150) {
    throw new functions.https.HttpsError("invalid-argument", "رقم الهاتف أو البريد الإلكتروني غير صالح.");
  }

  const uid = context.auth.uid;
  const agreementRef = db.collection("agreements").doc(agreementId);
  const agreementSnap = await agreementRef.get();
  if (!agreementSnap.exists) {
    throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
  }

  const agData = agreementSnap.data()!;
  if (!isMemberAuth(agData, context.auth)) {
    throw new functions.https.HttpsError("permission-denied", "غير مصرح لك بطلب رمز تحقق لهذا الميثاق.");
  }

  // Generate cryptographically secure 6-digit OTP
  const otp = crypto.randomInt(100000, 1000000).toString();
  const salt = crypto.randomBytes(16).toString("hex");
  const otpHash = crypto.createHmac("sha256", salt).update(otp).digest("hex");
  const expiresAtMillis = Date.now() + 5 * 60 * 1000; // 5 mins TTL

  const approvalId = `otp_${uid}_${Date.now()}_${crypto.randomBytes(4).toString("hex")}`;
  const approvalRef = agreementRef.collection("approvals").doc(approvalId);

  await approvalRef.set({
    agreementId,
    targetUid: uid,
    targetIdentifier,
    otpHash,
    otpSalt: salt,
    attempts: 0,
    maxAttempts: 5,
    used: false,
    verified: false,
    expiresAtMillis,
    participantUids: agData.participantUids || [uid],
    participantEmails: agData.participantEmails || [],
    participantPhones: agData.participantPhones || [],
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  // In production, deliver OTP via SMS/Email provider; never return raw OTP or secrets in response.
  return {
    success: true,
    challengeId: approvalId,
    expiresAtMillis,
    message: "تم إرسال رمز التحقق بنجاح.",
  };
});

// 2. verifyOtp Cloud Function
export const verifyOtp = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول للتحقق من الرمز.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");
  const challengeId = assertValidDocId(data?.challengeId, "معرّف التحدي");
  const enteredOtp = typeof data?.enteredOtp === "string" ? data.enteredOtp.trim() : "";
  if (!/^\d{4,10}$/.test(enteredOtp)) {
    throw new functions.https.HttpsError("invalid-argument", "صيغة رمز التحقق غير صالحة.");
  }

  const uid = context.auth.uid;
  const authToken = context.auth.token;
  const verifiedEmail = authToken.email_verified === true && typeof authToken.email === "string"
    ? authToken.email.toLowerCase()
    : "";
  const verifiedPhone = typeof authToken.phone_number === "string" ? authToken.phone_number : "";

  const agreementRef = db.collection("agreements").doc(agreementId);
  const approvalRef = agreementRef.collection("approvals").doc(challengeId);

  const txResult = await db.runTransaction(async (tx) => {
    const approvalSnap = await tx.get(approvalRef);
    if (!approvalSnap.exists) {
      throw new functions.https.HttpsError("not-found", "تحدي التحقق غير موجود.");
    }
    const record = approvalSnap.data()!;
    if (record.targetUid !== uid) {
      throw new functions.https.HttpsError("permission-denied", "هذا الرمز غير مخصص لحسابك.");
    }
    if (record.used) {
      throw new functions.https.HttpsError("failed-precondition", "تم استخدام هذا الرمز مسبقاً.");
    }
    if (record.attempts >= record.maxAttempts) {
      throw new functions.https.HttpsError("resource-exhausted", "تم استنفاد الحد الأقصى لمحاولات التحقق (5 محاولات).");
    }
    if (Date.now() > record.expiresAtMillis) {
      throw new functions.https.HttpsError("deadline-exceeded", "انتهت صلاحية رمز التحقق.");
    }

    const candidateHash = crypto.createHmac("sha256", String(record.otpSalt || "")).update(enteredOtp).digest("hex");
    const nextAttempts = record.attempts + 1;

    if (!timingSafeHexEquals(candidateHash, String(record.otpHash || ""))) {
      tx.update(approvalRef, {
        attempts: nextAttempts,
        used: nextAttempts >= record.maxAttempts,
      });
      return {
        verified: false,
        message: `رمز التحقق غير صحيح. المحاولات المتبقية: ${record.maxAttempts - nextAttempts}`,
        remainingAttempts: record.maxAttempts - nextAttempts,
        targetIdentifier: String(record.targetIdentifier || ""),
      };
    }

    const agreementSnap = await tx.get(agreementRef);

    tx.update(approvalRef, {
      attempts: nextAttempts,
      used: true,
      verified: true,
      verifiedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    if (agreementSnap.exists) {
      const agData = agreementSnap.data()!;
      const matchesIdentity = (entry: any) =>
        entry.uid === uid ||
        (verifiedEmail.length > 0 && entry.email?.toLowerCase() === verifiedEmail) ||
        (verifiedPhone.length > 0 && entry.phone === verifiedPhone);

      const parties = (agData.parties || []).map((p: any) => (matchesIdentity(p) ? { ...p, uid, verifiedPhone: true } : p));
      const witnesses = (agData.witnesses || []).map((w: any) => (matchesIdentity(w) ? { ...w, uid, verifiedPhone: true } : w));
      const participantUids = Array.from(new Set([...(agData.participantUids || []), uid]));

      tx.update(agreementRef, {
        parties,
        witnesses,
        participantUids,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    return {
      verified: true,
      message: "تم التحقق من الرمز بنجاح.",
      remainingAttempts: record.maxAttempts - nextAttempts,
      targetIdentifier: String(record.targetIdentifier || ""),
    };
  });

  // Update phoneVerified only if the OTP verified a phone identifier and transaction succeeded
  if (txResult.verified && /^\+?[0-9]{7,15}$/.test(txResult.targetIdentifier)) {
    await db.collection("users").doc(uid).set({
      phoneVerified: true,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });
  }

  return {
    verified: txResult.verified,
    message: txResult.message,
    remainingAttempts: txResult.remainingAttempts,
  };
});

// 3. signAgreement Cloud Function
export const signAgreement = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول للتوقيع.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");
  const biometricVerified = data?.biometricVerified === true;
  const credentialId = typeof data?.credentialId === "string" ? data.credentialId.trim().slice(0, 128) : "";
  const verificationMethod = typeof data?.verificationMethod === "string" && data.verificationMethod.trim()
    ? data.verificationMethod.trim().slice(0, 80)
    : "Biometric+OTP";
  const ipHash = typeof data?.ipHash === "string" && data.ipHash.trim()
    ? data.ipHash.trim().slice(0, 64)
    : "hash_ip";
  const uaHash = typeof data?.uaHash === "string" && data.uaHash.trim()
    ? data.uaHash.trim().slice(0, 64)
    : "hash_ua";

  const uid = context.auth.uid;
  const userSnap = await db.collection("users").doc(uid).get();
  const userData = userSnap.data() || {};
  const phoneVerified = userData.phoneVerified === true || typeof context.auth.token.phone_number === "string";
  const signerName = String(userData.fullName || context.auth.token.name || "مستخدم ميثاق").slice(0, 120);

  if (!phoneVerified && !biometricVerified && !credentialId) {
    throw new functions.https.HttpsError("failed-precondition", "يجب إكمال التحقق بالهاتف أو التوقيع البيومتري قبل التوقيع.");
  }

  const verifiedEmail = context.auth.token.email_verified === true && typeof context.auth.token.email === "string"
    ? context.auth.token.email.toLowerCase()
    : "";
  const verifiedPhone = typeof context.auth.token.phone_number === "string" ? context.auth.token.phone_number : "";

  const agreementRef = db.collection("agreements").doc(agreementId);
  const sigRef = agreementRef.collection("signatures").doc();
  const auditRef = agreementRef.collection("audit").doc();

  return await db.runTransaction(async (tx) => {
    const agSnap = await tx.get(agreementRef);
    if (!agSnap.exists) {
      throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
    }
    const agData = agSnap.data()!;
    if (agData.status !== "PENDING") {
      throw new functions.https.HttpsError("failed-precondition", "لا يمكن التوقيع إلا على ميثاق قيد الانتظار.");
    }
    if (!isMemberAuth(agData, context.auth!)) {
      throw new functions.https.HttpsError("permission-denied", "غير مصرح لك بتوقيع هذا الميثاق.");
    }

    let matchedAsParty = false;
    let matchedAsWitness = false;

    const parties = (agData.parties || []).map((p: any) => {
      const match = p.uid === uid ||
        (verifiedEmail.length > 0 && p.email?.toLowerCase() === verifiedEmail) ||
        (verifiedPhone.length > 0 && p.phone === verifiedPhone);
      if (match) {
        matchedAsParty = true;
        return {
          ...p,
          uid,
          verifiedPhone: phoneVerified || p.verifiedPhone === true,
          biometricVerified,
          approved: true,
          credentialId: credentialId || p.credentialId || null,
        };
      }
      return p;
    });

    const witnesses = (agData.witnesses || []).map((w: any) => {
      const match = w.uid === uid ||
        (verifiedEmail.length > 0 && w.email?.toLowerCase() === verifiedEmail) ||
        (verifiedPhone.length > 0 && w.phone === verifiedPhone);
      if (match) {
        matchedAsWitness = true;
        return {
          ...w,
          uid,
          verifiedPhone: phoneVerified || w.verifiedPhone === true,
          biometricVerified,
          approvedAtMillis: Date.now(),
          credentialId: credentialId || w.credentialId || null,
        };
      }
      return w;
    });

    if (!matchedAsParty && !matchedAsWitness) {
      throw new functions.https.HttpsError("permission-denied", "هويتك غير مدرجة ضمن الأطراف أو الشهود.");
    }

    const role = matchedAsParty ? "PARTY" : "WITNESS";
    const participantUids = Array.from(new Set([...(agData.participantUids || []), uid]));

    tx.update(agreementRef, {
      parties,
      witnesses,
      participantUids,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    const sigPayload: Record<string, unknown> = {
      agreementId,
      userId: uid,
      signerName,
      role,
      versionId: agData.currentVersionId || "v1",
      versionHash: agData.contentHash,
      phoneVerified,
      biometricVerified,
      verificationMethod,
      ipHash,
      uaHash,
      participantUids,
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      signedAt: admin.firestore.FieldValue.serverTimestamp(),
    };
    if (credentialId) {
      sigPayload.credentialId = credentialId;
    }

    tx.set(sigRef, sigPayload);
    tx.set(auditRef, {
      agreementId,
      action: "PARTY_DUAL_SIGNED",
      actorUid: uid,
      actorName: signerName,
      note: `توقيع موثّق (${role}) بنجاح.`,
      metadata: { role, versionId: agData.currentVersionId, biometricVerified },
      snapshotHash: agData.contentHash,
      participantUids,
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { success: true, signatureId: sigRef.id };
  });
});

// 4. approveAgreement Cloud Function (Transactional)
export const approveAgreement = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول للاعتماد.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");

  const uid = context.auth.uid;
  const agreementRef = db.collection("agreements").doc(agreementId);
  const auditRef = agreementRef.collection("audit").doc();

  return await db.runTransaction(async (tx) => {
    const agSnap = await tx.get(agreementRef);
    if (!agSnap.exists) {
      throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
    }
    const agData = agSnap.data()!;
    if (!isMemberAuth(agData, context.auth!)) {
      throw new functions.https.HttpsError("permission-denied", "غير مصرح لك باعتماد هذا الميثاق.");
    }
    if (agData.status !== "PENDING") {
      throw new functions.https.HttpsError("failed-precondition", "الميثاق ليس بانتظار الاعتماد.");
    }

    const parties = agData.parties || [];
    const unsignedParties = parties.filter((p: any) => !p.approved);
    if (parties.length === 0 || unsignedParties.length > 0) {
      throw new functions.https.HttpsError("failed-precondition", "لا يمكن اعتماد الاتفاق نهائياً قبل توقيع جميع الأطراف.");
    }

    const witnesses = agData.witnesses || [];
    const unsignedWitnesses = witnesses.filter((w: any) => !w.approvedAtMillis);
    if (unsignedWitnesses.length > 0) {
      throw new functions.https.HttpsError("failed-precondition", "لا يمكن اعتماد الاتفاق قبل موافقة جميع الشهود.");
    }

    // Compute Canonical Approved Hash
    const canonicalString = `${agData.agreementCode}|${agData.title}|${agData.amount}|${agData.contentHash}|${Date.now()}`;
    const approvedHash = crypto.createHash("sha256").update(canonicalString).digest("hex");

    const approvedSnapshot = {
      agreementCode: agData.agreementCode,
      title: agData.title,
      amount: agData.amount,
      currency: agData.currency,
      parties: parties.map((p: any) => ({ name: p.name, role: p.role, uid: p.uid || null })),
      witnesses: witnesses.map((w: any) => ({ name: w.name })),
      contentHash: agData.contentHash,
      approvedHash,
      finalizedByUid: uid,
    };

    tx.update(agreementRef, {
      status: "APPROVED",
      approvedSnapshot,
      approvedHash,
      lockedAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(auditRef, {
      agreementId,
      action: "APPROVED_AND_LOCKED",
      actorUid: uid,
      actorName: String(context.auth!.token.name || "مالك الميثاق").slice(0, 120),
      note: "تم الاعتماد النهائي بإجماع الأطراف والشهود وقفل الميثاق رقمياً.",
      metadata: { approvedHash },
      snapshotHash: agData.contentHash,
      participantUids: agData.participantUids || [uid],
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { success: true, approvedHash };
  });
});

// 5. requestAmendment Cloud Function
export const requestAmendment = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول لطلب تعديل.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");
  const reason = typeof data?.reason === "string" ? data.reason.trim().slice(0, 500) : "";
  if (reason.length < 3) {
    throw new functions.https.HttpsError("invalid-argument", "سبب التعديل يجب أن لا يقل عن 3 أحرف.");
  }

  const uid = context.auth.uid;
  const agreementRef = db.collection("agreements").doc(agreementId);
  const agreementSnap = await agreementRef.get();
  if (!agreementSnap.exists) {
    throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
  }
  const agData = agreementSnap.data()!;
  if (!isMemberAuth(agData, context.auth)) {
    throw new functions.https.HttpsError("permission-denied", "غير مصرح لك بطلب تعديل على هذا الميثاق.");
  }
  if (agData.status !== "APPROVED") {
    throw new functions.https.HttpsError("failed-precondition", "لا يمكن طلب تعديل إلا على اتفاق معتمد.");
  }

  const proposedTitle = typeof data?.proposedTitle === "string" && data.proposedTitle.trim().length >= 3
    ? data.proposedTitle.trim().slice(0, 160)
    : agData.title;
  const proposedDescription = typeof data?.proposedDescription === "string" && data.proposedDescription.trim().length >= 10
    ? data.proposedDescription.trim().slice(0, 5000)
    : agData.description;
  const rawAmount = data?.proposedAmount !== undefined ? Number(data.proposedAmount) : Number(agData.amount);
  if (!Number.isFinite(rawAmount) || rawAmount < 0 || rawAmount > 1_000_000_000) {
    throw new functions.https.HttpsError("invalid-argument", "المبلغ المقترح خارج النطاق المسموح.");
  }
  const diffItems = Array.isArray(data?.diffItems) ? data.diffItems.slice(0, 10) : [];

  const amendRef = agreementRef.collection("amendments").doc();
  const auditRef = agreementRef.collection("audit").doc();

  const verifiedEmail = context.auth.token.email_verified === true && typeof context.auth.token.email === "string"
    ? context.auth.token.email.toLowerCase()
    : "";
  const requiredPartyKeys = (agData.parties || []).map((p: any) =>
    p.uid ? `uid:${p.uid}` : p.email ? `email:${String(p.email).toLowerCase()}` : `phone:${p.phone || ""}`
  );
  const matchingCallerParty = (agData.parties || []).find((p: any) =>
    p.uid === uid || (verifiedEmail && String(p.email || "").toLowerCase() === verifiedEmail)
  );
  const callerPartyKey = matchingCallerParty
    ? (matchingCallerParty.uid ? `uid:${matchingCallerParty.uid}` : `email:${String(matchingCallerParty.email).toLowerCase()}`)
    : `uid:${uid}`;

  await db.runTransaction(async (tx) => {
    tx.set(amendRef, {
      agreementId,
      baseVersionId: agData.currentVersionId || "v1",
      proposedByUid: uid,
      proposedByName: String(context.auth?.token.name || "مقترح التعديل").slice(0, 120),
      reason,
      proposedTitle,
      proposedDescription,
      proposedAmount: rawAmount,
      proposedDueDate: String(agData.dueDate || "").slice(0, 40),
      proposedRights: agData.rights || [],
      proposedObligations: agData.obligations || [],
      proposedSpecialTerms: agData.specialTerms || [],
      diffItems: diffItems.length > 0 ? diffItems : [{ fieldLabel: "طلب تعديل", oldValue: "الحالي", newValue: reason }],
      requiredPartyKeys,
      approvedByUids: [uid],
      approvedPartyKeys: [callerPartyKey],
      status: "PENDING",
      participantUids: agData.participantUids || [uid],
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(auditRef, {
      agreementId,
      action: "AMENDMENT_REQUESTED",
      actorUid: uid,
      actorName: String(context.auth?.token.name || "مستخدم").slice(0, 120),
      note: `اقتراح تعديل جديد: ${reason.slice(0, 200)}`,
      metadata: { amendmentId: amendRef.id, reason },
      snapshotHash: agData.contentHash,
      participantUids: agData.participantUids || [uid],
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

  return { success: true, amendmentId: amendRef.id };
});

// 6. confirmPayment Cloud Function (Transactional)
export const confirmPayment = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول لتأكيد الدفعة.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");
  const paymentId = assertValidDocId(data?.paymentId, "معرّف الدفعة");
  const mode = typeof data?.mode === "string" ? data.mode.trim() : "";
  if (!["FULL", "PARTIAL", "NOT_RECEIVED"].includes(mode)) {
    throw new functions.https.HttpsError("invalid-argument", "نوع تأكيد الدفعة غير صالح.");
  }
  const note = typeof data?.note === "string" ? data.note.trim().slice(0, 500) : "";
  const witnessOtpChallengeId = typeof data?.witnessOtpChallengeId === "string"
    ? data.witnessOtpChallengeId.trim()
    : "";

  const uid = context.auth.uid;
  const verifiedEmail = context.auth.token.email_verified === true && typeof context.auth.token.email === "string"
    ? context.auth.token.email.toLowerCase()
    : "";
  const verifiedPhone = typeof context.auth.token.phone_number === "string" ? context.auth.token.phone_number : "";

  const agreementRef = db.collection("agreements").doc(agreementId);
  const payRef = agreementRef.collection("payments").doc(paymentId);
  const auditRef = agreementRef.collection("audit").doc();

  return await db.runTransaction(async (tx) => {
    const agreementSnap = await tx.get(agreementRef);
    if (!agreementSnap.exists) {
      throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
    }
    const agData = agreementSnap.data()!;
    if (!isMemberAuth(agData, context.auth!)) {
      throw new functions.https.HttpsError("permission-denied", "غير مصرح لك بتأكيد دفعات هذا الميثاق.");
    }

    const paySnap = await tx.get(payRef);
    if (!paySnap.exists) {
      throw new functions.https.HttpsError("not-found", "سجل الدفعة غير موجود.");
    }
    const payData = paySnap.data()!;
    if (payData.status !== "PENDING_CONFIRMATION") {
      throw new functions.https.HttpsError("failed-precondition", "هذه الدفعة مؤكدة أو محسومة مسبقاً.");
    }

    const isDistinctRecipient = uid !== payData.recordedBy;
    let witnessVerified = false;

    if (witnessOtpChallengeId) {
      assertValidDocId(witnessOtpChallengeId, "معرّف تحدي الشاهد");
      const otpRef = agreementRef.collection("approvals").doc(witnessOtpChallengeId);
      const otpSnap = await tx.get(otpRef);
      const isWitness = (agData.witnesses || []).some((w: any) =>
        w.uid === uid ||
        (verifiedEmail.length > 0 && w.email?.toLowerCase() === verifiedEmail) ||
        (verifiedPhone.length > 0 && w.phone === verifiedPhone)
      );
      if (
        isWitness &&
        otpSnap.exists &&
        otpSnap.data()!.agreementId === agreementId &&
        otpSnap.data()!.targetUid === uid &&
        otpSnap.data()!.verified === true &&
        otpSnap.data()!.used === true
      ) {
        witnessVerified = true;
      }
    }

    if (!isDistinctRecipient && !witnessVerified) {
      throw new functions.https.HttpsError("permission-denied", "لا يمكنك تأكيد دفعة سجلتها بنفسك دون مستلم آخر أو شاهد معتمد بـ OTP.");
    }

    let finalAmount = Number(payData.amount);
    let finalStatus = "CONFIRMED";
    if (mode === "PARTIAL") {
      const candidate = Number(data?.confirmedAmount);
      if (!Number.isFinite(candidate) || candidate <= 0 || candidate >= Number(payData.amount)) {
        throw new functions.https.HttpsError("invalid-argument", "في الاستلام الجزئي، يجب أن يكون المبلغ المؤكد أكبر من 0 وأقل من قيمة الدفعة.");
      }
      finalAmount = candidate;
      finalStatus = "PARTIAL_CONFIRMED";
    } else if (mode === "NOT_RECEIVED") {
      finalAmount = 0;
      finalStatus = "NOT_RECEIVED";
    }

    const confirmedBy = Array.from(new Set([...(payData.confirmedBy || []), uid])).slice(0, 10);
    const payUpdate: Record<string, unknown> = {
      confirmedBy,
      confirmedAmount: finalAmount,
      confirmationMode: mode,
      status: finalStatus,
    };
    if (note) {
      payUpdate.confirmationNote = note;
    }
    if (witnessVerified) {
      payUpdate.witnessUid = uid;
      payUpdate.witnessOtpVerified = true;
    }

    tx.update(payRef, payUpdate);

    if (finalAmount > 0) {
      const newPaidTotal = (Number(agData.paidTotal) || 0) + finalAmount;
      tx.update(agreementRef, {
        paidTotal: newPaidTotal,
        lastConfirmedPaymentId: paymentId,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    tx.set(auditRef, {
      agreementId,
      action: `PAYMENT_${mode}`,
      actorUid: uid,
      actorName: String(context.auth!.token.name || "مؤكد الدفعة").slice(0, 120),
      note: `توثيق حالة الدفعة (${mode}) بمبلغ ${finalAmount}.`,
      metadata: { paymentId, mode, confirmedAmount: finalAmount },
      snapshotHash: agData.contentHash,
      participantUids: agData.participantUids || [uid],
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return { success: true, status: finalStatus };
  });
});

// 7. generateCertificate Cloud Function
export const generateCertificate = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول لتوليد الشهادة.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");

  const uid = context.auth.uid;
  const agreementRef = db.collection("agreements").doc(agreementId);
  const agreementSnap = await agreementRef.get();
  if (!agreementSnap.exists) {
    throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
  }

  const agData = agreementSnap.data()!;
  if (!isMemberAuth(agData, context.auth)) {
    throw new functions.https.HttpsError("permission-denied", "غير مصرح لك بتوليد شهادة لهذا الميثاق.");
  }
  if (agData.status !== "APPROVED") {
    throw new functions.https.HttpsError("failed-precondition", "لا يمكن توليد شهادة إلا لاتفاق معتمد نهائياً.");
  }

  const publicId = crypto.randomBytes(12).toString("hex");
  const secretPin = crypto.randomInt(100000, 1000000).toString();
  const secretPinSalt = crypto.randomBytes(8).toString("hex");
  const secretPinHash = crypto.createHmac("sha256", secretPinSalt).update(secretPin).digest("hex");
  const verifyUrl = `https://meethaq.app/verify/${publicId}`;

  const pdfDoc = await PDFDocument.create();
  const page = pdfDoc.addPage([595.28, 841.89]);
  const font = await pdfDoc.embedFont(StandardFonts.HelveticaBold);
  const fontReg = await pdfDoc.embedFont(StandardFonts.Helvetica);

  page.drawText("MEETHAQ - DIGITAL AGREEMENT CERTIFICATE", {
    x: 50,
    y: 780,
    size: 18,
    font,
    color: rgb(0.05, 0.1, 0.25),
  });

  page.drawText(`Agreement Code: ${agData.agreementCode || agreementId}`, { x: 50, y: 745, size: 12, font: fontReg, color: rgb(0.2, 0.2, 0.2) });
  page.drawText(`Status: VERIFIED & LOCKED`, { x: 50, y: 725, size: 12, font: fontReg, color: rgb(0.2, 0.2, 0.2) });
  page.drawText(`Approved Hash: ${agData.approvedHash || "N/A"}`, { x: 50, y: 695, size: 9, font: fontReg, color: rgb(0.4, 0.4, 0.4) });
  page.drawText(`Verify URL: ${verifyUrl}`, { x: 50, y: 675, size: 10, font: fontReg, color: rgb(0, 0.3, 0.8) });

  const certId = db.collection("certificates").doc().id;

  // Store only non-PII verification metadata on the public certificate document
  await db.collection("certificates").doc(publicId).set({
    certId,
    agreementId,
    agreementCode: agData.agreementCode,
    title: agData.title,
    status: "ACTIVE",
    approvedHash: agData.approvedHash || "",
    secretPinSalt,
    secretPinHash,
    verifyUrl,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const participantUids: string[] = Array.isArray(agData.participantUids) ? agData.participantUids : [uid];
  const certHash = String(agData.approvedHash || agData.contentHash || crypto.createHash("sha256").update(publicId).digest("hex"));
  const batch = db.batch();
  for (const pUid of participantUids) {
    if (typeof pUid === "string" && pUid.length > 0) {
      const vaultRef = db.collection("users").doc(pUid).collection("vault").doc();
      batch.set(vaultRef, {
        userId: pUid,
        title: `شهادة توثيق: ${String(agData.title || "").slice(0, 120)}`,
        category: "CERTIFICATES",
        referenceCode: publicId.slice(0, 64),
        sha256Hash: certHash,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
  }
  await batch.commit();

  return {
    success: true,
    publicId,
    verifyUrl,
    secretPin,
  };
});

// 8. openDispute Cloud Function
export const openDispute = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول لفتح نزاع.");
  }
  const agreementId = assertValidDocId(data?.agreementId, "معرّف الميثاق");
  const disputeType = typeof data?.disputeType === "string" ? data.disputeType.trim().slice(0, 80) : "";
  const details = typeof data?.details === "string" ? data.details.trim().slice(0, 2000) : "";
  if (disputeType.length < 2 || details.length < 10) {
    throw new functions.https.HttpsError("invalid-argument", "بيانات النزاع يجب أن تتضمن النوع وتفاصيل لا تقل عن 10 أحرف.");
  }
  const evidenceNotes = Array.isArray(data?.evidenceNotes || data?.evidenceItems)
    ? (data.evidenceNotes || data.evidenceItems).map((item: unknown) => String(item).trim().slice(0, 500)).filter(Boolean).slice(0, 10)
    : [];

  const uid = context.auth.uid;
  const agreementRef = db.collection("agreements").doc(agreementId);

  const disputeRef = agreementRef.collection("disputes").doc();
  const auditRef = agreementRef.collection("audit").doc();

  await db.runTransaction(async (tx) => {
    const agreementSnap = await tx.get(agreementRef);
    if (!agreementSnap.exists) {
      throw new functions.https.HttpsError("not-found", "الميثاق غير موجود.");
    }
    const agData = agreementSnap.data()!;
    if (!isMemberAuth(agData, context.auth!)) {
      throw new functions.https.HttpsError("permission-denied", "غير مصرح لك بفتح نزاع على هذا الميثاق.");
    }
    if (agData.status !== "PENDING" && agData.status !== "APPROVED") {
      throw new functions.https.HttpsError("failed-precondition", "لا يمكن فتح نزاع من الحالة الحالية للميثاق.");
    }

    const updatedUids = Array.from(new Set([...(agData.participantUids || []), uid]));

    tx.update(agreementRef, {
      status: "DISPUTED",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(disputeRef, {
      agreementId,
      openedBy: uid,
      openedByName: String(context.auth!.token.name || "مستخدِم").slice(0, 120),
      type: disputeType,
      details,
      evidenceNotes,
      replies: [],
      status: "OPEN",
      participantUids: updatedUids,
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(auditRef, {
      agreementId,
      action: "DISPUTE_OPENED",
      actorUid: uid,
      actorName: String(context.auth!.token.name || "مستخدم").slice(0, 120),
      note: `فتح نزاع جديد (${disputeType}): ${details.substring(0, 80)}`,
      metadata: { disputeId: disputeRef.id, disputeType },
      snapshotHash: agData.contentHash,
      participantUids: updatedUids,
      participantEmails: agData.participantEmails || [],
      participantPhones: agData.participantPhones || [],
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

  return { success: true, disputeId: disputeRef.id };
});

// 9. submitInheritanceRequest Cloud Function
export const submitInheritanceRequest = functions.https.onCall(async (data, context) => {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "يجب تسجيل الدخول لتقديم طلب الممثل القانوني/الورثة.");
  }
  const deceasedEmailOrPhone = typeof data?.deceasedEmailOrPhone === "string"
    ? data.deceasedEmailOrPhone.trim().slice(0, 150)
    : "";
  const legalReason = typeof data?.legalReason === "string"
    ? data.legalReason.trim().slice(0, 2000)
    : "";
  if (deceasedEmailOrPhone.length < 3 || legalReason.length < 10) {
    throw new functions.https.HttpsError("invalid-argument", "بيانات الطلب غير مكتملة أو قصيرة جداً.");
  }
  const documents = Array.isArray(data?.documents)
    ? data.documents.map((docItem: unknown) => String(docItem).trim().slice(0, 300)).filter(Boolean).slice(0, 10)
    : [];

  const uid = context.auth.uid;
  const requestRef = db.collection("inheritanceRequests").doc();

  await requestRef.set({
    requesterUid: uid,
    requesterName: String(context.auth.token.name || "ممثل قانوني").slice(0, 120),
    deceasedEmailOrPhone,
    legalReason,
    documents,
    status: "PENDING_REVIEW",
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  return { success: true, requestId: requestRef.id };
});
