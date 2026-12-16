function createBasicAuthorization(username, password) {
  const credentials = new TextEncoder().encode(`${username}:${password}`);
  let binary = "";
  for (const byte of credentials) {
    binary += String.fromCharCode(byte);
  }
  return `Basic ${btoa(binary)}`;
}

module.exports = { createBasicAuthorization };
